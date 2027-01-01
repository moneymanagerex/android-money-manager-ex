/*
 * Copyright (C) 2012-2018 The Android Money Manager Ex Project Team
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.money.manager.ex.sync;

import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Messenger;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;

import com.money.manager.ex.Constants;
import com.money.manager.ex.MmexApplication;
import com.money.manager.ex.R;
import com.money.manager.ex.core.IntentFactory;
import com.money.manager.ex.core.UIHelper;
import com.money.manager.ex.core.database.DatabaseManager;
import com.money.manager.ex.home.DatabaseMetadata;
import com.money.manager.ex.home.DatabaseMetadataFactory;
import com.money.manager.ex.home.MainActivity;
import com.money.manager.ex.home.RecentDatabasesProvider;
import com.money.manager.ex.settings.AppSettings;
import com.money.manager.ex.settings.SyncPreferences;
import com.money.manager.ex.utils.MmxDatabaseUtils;
import com.money.manager.ex.utils.MmxDate;
import com.money.manager.ex.utils.MmxDateTimeUtils;
import com.money.manager.ex.utils.NetworkUtils;
import com.money.manager.ex.utils.NotificationUtils;

import java.io.InputStream;

import javax.inject.Inject;

import dagger.Lazy;
import io.reactivex.Observable;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;
import timber.log.Timber;

/**
 * Class used to manage the database file synchronization process.
 */
public class SyncManager {

//    public static long scheduledJobId = Constants.NOT_SET;

    private boolean isRemoteFileAccessibleExist = false;

    @Inject Lazy<MmxDateTimeUtils> dateTimeUtilsLazy;

    @Inject
    public SyncManager(Context context) {
        mContext = context;

        MmexApplication.getApp().iocComponent.inject(this);
    }

    @Inject Lazy<RecentDatabasesProvider> mDatabases;

    private final Context mContext;
    private SyncPreferences mPreferences;

    static private Boolean isInCloudCreationMode = false;

    /**
     * Checks if cloud sync (PocketBase) is enabled for the current database.
     */
    public static boolean isCloudSyncEnabled() {
        if (Boolean.TRUE.equals(isInCloudCreationMode)) {
            return true;
        }

        RecentDatabasesProvider provider = MmexApplication.getApp().iocComponent.recentDatabasesProvider();
        if (provider == null) return false;
        DatabaseMetadata current = provider.getCurrent();
        if (current == null) return false;

        return current.isRemoteSyncServer();
    }

    public static void setIsInCloudCreationMode(Boolean mode) {
        isInCloudCreationMode = mode;
    }

    public static Boolean getIsInCloudCreationMode() {
        return isInCloudCreationMode ;
    }

    public void abortScheduledUpload() {
        Timber.d("Aborting scheduled sync");

        PendingIntent pendingIntent = getPendingIntentForDelayedUpload();
        getAlarmManager().cancel(pendingIntent);
/*
        if (scheduledJobId != Constants.NOT_SET) {
            WorkManager.getInstance(getContext()).cancelWorkById(scheduledJobId);
        }
*/
    }

    public Context getContext() {
        return mContext;
    }

    /**
     * Performs checks if automatic synchronization should be performed.
     * Used also on immediate upload after file changed.
     * @return boolean indicating if auto sync should be done.
     */
    public boolean canSync() {
        if (isCloudSyncEnabled()) {
            return true;
        }

        if (!isPhoneStorage()) {
            // check if online
            if (!isActive()) return false;

            // should we sync only on wifi?
            if (getPreferences().shouldSyncOnlyOnWifi()) {
                Timber.d("Preferences set to sync on WiFi only.");

                // check if we are on WiFi connection.
                NetworkUtils network = new NetworkUtils(getContext());
                if (!network.isOnWiFi()) {
                    Timber.i("Not on WiFi connection. Not synchronizing.");
                    return false;
                }
            }
        } else {
            if (TextUtils.isEmpty(getRemotePath())) return false;
        }

        // Try to catch error if Remote provider does not support read.
        if (!isRemoteFileAccessible(false)){
            notifyUserSyncFailed(getContext(), R.string.remote_unavailable,R.string.request_reopen);
            return false;
        }
        return true;
    }

    public boolean isRemoteFileAccessible(boolean showAlert) {
        // check if remote file is accessible
        isRemoteFileAccessibleExist = false;
        String remotePath = getRemotePath();

        Thread thread = new Thread(() -> {
            try {
                InputStream inputStream = getContext().getContentResolver().openInputStream(Uri.parse(remotePath));
                inputStream.close();
                isRemoteFileAccessibleExist = true;
            } catch (Exception e) {
                Timber.v(e);
            }
        });
        thread.start();
        try {
            thread.join(4000); // setup limit to fix dump
        } catch (InterruptedException e) {
            isRemoteFileAccessibleExist = false;
        }

        if (!isRemoteFileAccessibleExist) {
            if (showAlert) {
                Toast.makeText(getContext(), R.string.remote_unavailable, Toast.LENGTH_SHORT).show();
                Timber.i("Remote file is no longer available.");
                NotificationManager notificationManager = (NotificationManager) getContext()
                        .getSystemService(Context.NOTIFICATION_SERVICE);

                NotificationUtils.createNotificationChannel(getContext(), NotificationUtils.CHANNEL_ID_REMOTEFILE);

                NotificationCompat.Builder builder = new NotificationCompat.Builder(getContext(), NotificationUtils.CHANNEL_ID_REMOTEFILE)
                        .setAutoCancel(true)
                        .setSmallIcon(R.drawable.ic_stat_notification)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setContentTitle(getContext().getString(R.string.remote_unavailable))
                        .setContentText(getContext().getString(R.string.request_reopen) + remotePath);

                Intent startMain = getRestartIntent(getContext(), R.string.remote_unavailable,R.string.request_reopen);
                PendingIntent startMainPendingIntent = PendingIntent.getActivity(getContext(), 0, startMain, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                builder.addAction(R.drawable.ic_stat_notification,
                        getContext().getString(R.string.request_reopen),
                        startMainPendingIntent);

                Notification notification = builder.build();
                notificationManager.notify(1, notification);

            }
            return false;
        }
        return true;
    }


    /**
     * Gets last saved datetime of the remote file modification from the preferences.
     * Get the saved date from Database Metadata.
     * @param remotePath file name, key
     * @return date of last modification
     */
    @Deprecated
    public MmxDate getRemoteLastModifiedDatePreferenceFor(String remotePath) {
        String dateString = getPreferences().get(remotePath, null);
        if (TextUtils.isEmpty(dateString)) return null;

        return new MmxDate(dateString, Constants.ISO_8601_FORMAT);
    }

    public String getRemotePath() {
        DatabaseMetadata db = getDatabases().getCurrent();
        if (db == null) return null;

        return db.remotePath;
    }

    private boolean isPhoneStorage() {
        String remotePath = getRemotePath();
        if (TextUtils.isEmpty(remotePath)) {
            return false;
        }

        return Uri.parse(remotePath).getAuthority().startsWith("com.android");
    }

    public void invokeSyncService(String action) {
        // Validation.
        String remoteFile = getRemotePath();
        // We need a value in remote file name preferences.
        if (TextUtils.isEmpty(remoteFile)) return;

        // Action

        AlertDialog progressDialog = null;
        // Create progress dialog only if called from the UI.
        if ((getContext() instanceof AppCompatActivity)) {
            AlertDialog.Builder builder = new AlertDialog.Builder(getContext()); // Replace with 'getContext()' if in fragment
            LayoutInflater inflater = LayoutInflater.from(getContext());

            // Inflate the custom layout
            View view = inflater.inflate(R.layout.progress_dialog, null);
            builder.setView(view);
            builder.setCancelable(false);  // Disable cancel if needed

            progressDialog = builder.create();

            progressDialog.show();
        }

        DatabaseMetadata current = mDatabases.get().getCurrent();
        Messenger messenger = null;
        if (getContext() instanceof AppCompatActivity) {
            // Messenger handles received messages from the sync service. Can run only in a looper thread.
            messenger = new Messenger(new SyncServiceMessageHandler(getContext(), progressDialog));
        }

        Intent syncServiceIntent = IntentFactory.getSyncServiceIntent(getContext(), action, current.localPath, current.remotePath, messenger, getPreferences().shouldSyncMergeDatabase());
        // start service
        SyncService.enqueueWork(getContext(), syncServiceIntent);
    }

    /**
     * Indicates whether synchronization service can be performed
     * remote file is set.
     * @return A boolean indicating that sync service can be performed.
     */
    private boolean isActive() {
        // network is online.
        NetworkUtils networkUtils = new NetworkUtils(getContext());
        if (!networkUtils.isOnline()) {
            Timber.i("Not online.");
            return false;
        }

        // Remote file must be set.
        return !TextUtils.isEmpty(getRemotePath());
    }

    /**
     * Resets the synchronization preferences and cache.
     */
    void resetPreferences() {
        getPreferences().clear();
    }

    public void setSyncInterval(int minutes) {
        getPreferences().setSyncInterval(minutes);
    }

    public void startSyncServiceHeartbeat() {
        Intent intent = new Intent(getContext(), SyncSchedulerBroadcastReceiver.class);
        intent.setAction(SyncSchedulerBroadcastReceiver.ACTION_START);
        getContext().sendBroadcast(intent);

        // SyncSchedulerBroadcastReceiver does not receive a broadcast when using LocalManager!
//        LocalBroadcastManager.getInstance(getContext()).sendBroadcast(intent);

        // todo migrate to JobManager.
//        new JobRequest.Builder(SyncConstants.INTENT_ACTION_SYNC)
//                .setPeriodic()
//                .build()
//                .schedule();
    }

    public void stopSyncServiceAlarm() {
        Intent intent = new Intent(mContext, SyncSchedulerBroadcastReceiver.class);
        intent.setAction(SyncSchedulerBroadcastReceiver.ACTION_STOP);
        getContext().sendBroadcast(intent);
        // SyncSchedulerBroadcastReceiver does not receive a broadcast when using LocalManager!
//        LocalBroadcastManager.getInstance(getContext()).sendBroadcast(intent);

        // todo use JobManager.
    }

    public void triggerSynchronization() {
        triggerSynchronization(SyncConstants.INTENT_ACTION_SYNC);
    }

    public void triggerStartupSync() {
        triggerSynchronization(SyncConstants.INTENT_ACTION_STARTUP_SYNC);
    }

    private void triggerSynchronization(String action) {
        // fix for empty db
        if (mDatabases.get().getCurrent() == null ) {
            return;
        }

        if (isCloudSyncEnabled()) {
            triggerCloudSync();
            return;
        }

        if (!canSync())  return;

        // Make sure that the current database is also the one linked in the cloud.
        String localPath = new DatabaseManager(getContext()).getDatabasePath();
        if (TextUtils.isEmpty(localPath)) {
            new UIHelper(getContext()).showToast(R.string.filenames_differ);
            return;
        }

        String remotePath = getRemotePath();
        if (TextUtils.isEmpty(remotePath)) {
            Toast.makeText(getContext(), R.string.select_remote_file, Toast.LENGTH_SHORT).show();
            return;
        }

        invokeSyncService(action);
    }

    private void triggerCloudSync() {
        Timber.d("Triggering PocketBase cloud sync");

        PocketBaseClient client = PocketBaseClient.getInstance(mContext);
        if (!client.isAuthenticated() && !SyncManager.getIsInCloudCreationMode()) {
            Timber.w("PocketBase not authenticated. Showing setup screen.");
            Intent intent = new Intent(mContext, PocketBaseSetupActivity.class);

            // Check if we should use re-login mode
            DatabaseMetadata current = mDatabases.get().getCurrent();
            if (current != null && current.isPocketBase()) {
                intent.putExtra(PocketBaseSetupActivity.EXTRA_RE_LOGIN, true);
            }

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            mContext.startActivity(intent);
            return;
        }

        AlertDialog progressDialog = null;
        TextView progressMessage = null;
        if (mContext instanceof AppCompatActivity) {
            AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
            LayoutInflater inflater = LayoutInflater.from(mContext);
            View view = inflater.inflate(R.layout.progress_dialog, null);
            progressMessage = view.findViewById(R.id.progress_message);
            builder.setView(view);
            builder.setCancelable(false);
            progressDialog = builder.create();
            progressDialog.show();
        }

        final AlertDialog finalProgressDialog = progressDialog;
        final TextView finalProgressMessage = progressMessage;

        Observable.fromCallable(() -> {
            PocketBaseSyncEngine engine = new PocketBaseSyncEngine(mContext);
            return engine.synchronize((tableName, action) -> {
                if (finalProgressMessage != null && mContext instanceof AppCompatActivity) {
                    ((AppCompatActivity) mContext).runOnUiThread(() -> {
                        finalProgressMessage.setText(action + " " + tableName + "...");
                    });
                }
            });
        })
        .subscribeOn(Schedulers.io())
        .observeOn(AndroidSchedulers.mainThread())
        .subscribe(success -> {
            if (finalProgressDialog != null) finalProgressDialog.dismiss();
            if (success) {
                Timber.i("PocketBase sync completed");
                // Toast.makeText(mContext, "Sync Complete", Toast.LENGTH_SHORT).show();
                
                // Refresh MainActivity if we are currently there
                if (mContext instanceof MainActivity) {
                    ((MainActivity) mContext).refreshData();
                }
            } else {
                Timber.e("PocketBase sync failed");
                PocketBaseClient pbClient = PocketBaseClient.getInstance(mContext);
                if (!pbClient.isAuthenticated()) {
                    Toast.makeText(mContext, R.string.session_expired_please_login_again, Toast.LENGTH_LONG).show();
                    Intent loginIntent = new Intent(mContext, PocketBaseSetupActivity.class);
                    loginIntent.putExtra(PocketBaseSetupActivity.EXTRA_RE_LOGIN, true);
                    loginIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    mContext.startActivity(loginIntent);
                } else {
                    Toast.makeText(mContext, R.string.error, Toast.LENGTH_LONG).show();
                }
            }
        }, throwable -> {
            if (finalProgressDialog != null) finalProgressDialog.dismiss();
            Timber.e(throwable, "PocketBase sync failed");
            // Toast.makeText(mContext, "Sync Failed: " + throwable.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    public void triggerDownload() {
        if (isCloudSyncEnabled()) {
            triggerCloudSync();
        } else {
            invokeSyncService(SyncConstants.INTENT_ACTION_DOWNLOAD);
        }
    }

    public void triggerUpload() {
        if (isCloudSyncEnabled()) {
            triggerCloudSync();
        } else {
            invokeSyncService(SyncConstants.INTENT_ACTION_UPLOAD);
        }
    }

    /**
     * Sets the downloaded database as current. Restarts the Main Activity.
     */
    public void useDownloadedDatabase() {
        // Do this only if called from an activity.
        if (!(getContext() instanceof AppCompatActivity)) return;

        MmxDatabaseUtils dbUtils = new MmxDatabaseUtils(getContext());
        String localFile = new DatabaseManager(getContext()).getDatabasePath();

        DatabaseMetadata db = getDatabases().get(localFile);
        if (db == null) {
            db = DatabaseMetadataFactory.getInstance(localFile, getRemotePath());
        }
        boolean isDbSet = dbUtils.useDatabase(db);

        if (!isDbSet) {
            Timber.w("could not change the database");
            return;
        }

        Intent intent = IntentFactory.getMainActivityNew(getContext());
        // Send info to not check for updates as it is redundant in this case.
        intent.putExtra(MainActivity.EXTRA_SKIP_REMOTE_CHECK, true);
        getContext().startActivity(intent);
    }

    private RecentDatabasesProvider getDatabases() {
        return mDatabases.get();
    }

    private SyncPreferences getPreferences() {
        if (mPreferences == null) {
            mPreferences = new SyncPreferences(getContext());
        }
        return mPreferences;
    }

    private void markLocalFileChanged(boolean changed) {
        String localPath = new AppSettings(getContext()).getDatabaseSettings().getDatabasePath();
        DatabaseMetadata currentDbEntry = getDatabases().get(localPath);

        if (currentDbEntry.isLocalFileChanged == changed) return;

        currentDbEntry.isLocalFileChanged = changed;
        getDatabases().save();
    }

    /**
     * Schedule delayed upload via timer.
     */
    private void scheduleDelayedUpload() {
        PendingIntent pendingIntent = getPendingIntentForDelayedUpload();
        AlarmManager alarm = getAlarmManager();

        Timber.d("Setting delayed upload alarm.");

        // start the sync service after 30 seconds.
        alarm.set(AlarmManager.RTC_WAKEUP, new MmxDate().getMillis() + 30*1000, pendingIntent);
    }

    private PendingIntent getPendingIntentForDelayedUpload() {
        DatabaseMetadata db = getDatabases().getCurrent();

        Intent intent = new Intent(getContext(), SyncService.class);

        intent.setAction(SyncConstants.INTENT_ACTION_SYNC);

        intent.putExtra(SyncConstants.INTENT_EXTRA_LOCAL_FILE, db.localPath);
        intent.putExtra(SyncConstants.INTENT_EXTRA_REMOTE_FILE, db.remotePath);

        return PendingIntent.getService(getContext(),
                SyncConstants.REQUEST_DELAYED_SYNC,
                intent, PendingIntent.FLAG_CANCEL_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }

    private AlarmManager getAlarmManager() {
        return (AlarmManager) getContext().getSystemService(Context.ALARM_SERVICE);
    }

    private Intent getRestartIntent(Context context, int resTitle, int resBody) {
        Intent localIntent = new Intent(context, MainActivity.class);
        localIntent.setAction(SyncConstants.REQUEST_CONFLICT_PROMPT);
        localIntent.putExtra(SyncConstants.REQUEST_CONFLICT_PROMPT_TITLE, resTitle);
        localIntent.putExtra(SyncConstants.REQUEST_CONFLICT_PROMPT_BODY, resBody);
        return localIntent;
    }

    public void notifyUserSyncFailed(Context context, int resTitle, int resBody){
        Intent localIntent = getRestartIntent(context, resTitle, resBody);
        localIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK); // to start the activity from the background
        try {
            context.startActivity(localIntent);
        } catch ( Exception ex ) {
            Timber.i("Sync Conflict");
        }
    }

}
