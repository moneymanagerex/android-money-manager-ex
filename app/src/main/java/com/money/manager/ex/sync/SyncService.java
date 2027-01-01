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

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteException;
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException;
import android.net.Uri;
import android.os.Message;
import android.os.Messenger;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.core.app.JobIntentService;
import androidx.core.app.NotificationCompat;

import com.money.manager.ex.MmexApplication;
import com.money.manager.ex.R;
import com.money.manager.ex.core.IntentFactory;
import com.money.manager.ex.core.docstorage.DatabaseSyncState;
import com.money.manager.ex.core.docstorage.FileStorageHelper;
import com.money.manager.ex.home.DatabaseMetadata;
import com.money.manager.ex.home.MainActivity;
import com.money.manager.ex.home.RecentDatabasesProvider;
import com.money.manager.ex.sync.events.SyncStartingEvent;
import com.money.manager.ex.sync.events.SyncStoppingEvent;
import com.money.manager.ex.sync.merge.DataMerger;
import com.money.manager.ex.utils.NetworkUtils;
import com.money.manager.ex.utils.NotificationUtils;

import org.greenrobot.eventbus.EventBus;

import java.io.File;
import java.io.IOException;

import javax.inject.Inject;

import rx.subscriptions.CompositeSubscription;
import timber.log.Timber;

/**
 * The background service that synchronizes the database file.
 * It is being invoked by the timer.
 * It displays the sync notification and invokes the cloud api.
 * <p>
 * Changed to JobIntentService as per
 * <a href="https://android.jlelse.eu/keep-those-background-services-working-when-targeting-android-oreo-sdk-26-cbf6cc2bdb7f">...</a>
 * to make it compatible with Android 8 Oreo.
 */
public class SyncService
        extends JobIntentService {

    public static final int SYNC_JOB_ID = 1000;
    public static final String INTENT_EXTRA_MESSENGER = "com.money.manager.ex.sync.MESSENGER";

    private static final int FOREGROUND_NOTIFICATION_ID = 2; // A unique ID for the foreground notification

//    public SyncService() {
//        super("com.money.manager.ex.sync.SyncService");
//    }

    @Inject
    RecentDatabasesProvider recentDatabasesProvider;

    private CompositeSubscription compositeSubscription;
    private NotificationManager mNotificationManager;

    @Override
    public void onCreate() {
        super.onCreate();

        compositeSubscription = new CompositeSubscription();
        mNotificationManager = (NotificationManager) getApplicationContext()
                .getSystemService(Context.NOTIFICATION_SERVICE);

        MmexApplication.getApp().iocComponent.inject(this);
    }

    @Override
    protected void onHandleWork(@NonNull Intent intent) {
        String action = intent != null
                ? intent.getAction()
                : "null";
        Timber.d("Running sync job: %s", action);

        // Be sure to use correct notification channel
        NotificationUtils.createNotificationChannel(getApplicationContext(), NotificationUtils.CHANNEL_ID_SYNC_IN_PROCESS);
        Notification notification = new NotificationCompat.Builder(this, NotificationUtils.CHANNEL_ID_SYNC_IN_PROCESS)
                .setContentTitle("Synchronizing database")
                .setContentText("Sync in progress...")
                .setSmallIcon(R.drawable.ic_menu_sync) // Use an appropriate icon
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
        // Try to promote the service to the foreground. If the system disallows
        // starting a foreground service in this context (e.g. when running as a
        // JobIntentService on some Android versions), fall back to posting a
        // regular notification so the user still sees progress.
        boolean promotedToForeground = false;
        try {
            // This call promotes the service to the foreground.
            // It MUST be called within a few seconds of the service starting.
            startForeground(FOREGROUND_NOTIFICATION_ID, notification);
            promotedToForeground = true;
        } catch (Throwable t) {
            // ForegroundServiceStartNotAllowedException or other runtime errors
            // may be thrown when startForeground is not permitted. Fall back to
            // showing a normal notification.
            Timber.w(t, "startForeground not allowed, falling back to notification");
            if (mNotificationManager != null) {
                try {
                    mNotificationManager.notify(FOREGROUND_NOTIFICATION_ID, notification);
                } catch (Exception e) {
                    Timber.e(e, "Failed to post fallback notification");
                }
            }
        }

        try {
            // *** STEP 3.2: Wrap your entire sync logic in a try-finally block ***
            // This ensures stopForeground() is always called.


            // Check if there is a messenger. Used to send the messages back.
            Messenger outMessenger = null;
            if (intent.getExtras().containsKey(SyncService.INTENT_EXTRA_MESSENGER)) {
                outMessenger = intent.getParcelableExtra(SyncService.INTENT_EXTRA_MESSENGER);
            }
            boolean prefMergeOnSync = intent.getBooleanExtra(SyncConstants.INTENT_EXTRA_PREF_MERGE_ON_SYNC, false);

            String localFilename = intent.getStringExtra(SyncConstants.INTENT_EXTRA_LOCAL_FILE);
            String remoteFilename = intent.getStringExtra(SyncConstants.INTENT_EXTRA_REMOTE_FILE);
            // check if file is correct
            if (TextUtils.isEmpty(localFilename) || TextUtils.isEmpty(remoteFilename)) {
//            sendStopEvent();
                return;
            }

            // check if the device is online.
            NetworkUtils network = new NetworkUtils(getApplicationContext());
            if (!network.isOnline() && !Uri.parse(remoteFilename).getAuthority().startsWith("com.android")) {
                Timber.i("Can't sync. Device not online.");
                sendMessage(outMessenger, SyncServiceMessage.NOT_ON_WIFI);
//            sendStopEvent();
                return;
            }

            File localFile = new File(localFilename);
            DatabaseMetadata currentDb = this.recentDatabasesProvider.get(localFile.getAbsolutePath());
            FileStorageHelper storage = new FileStorageHelper(getApplicationContext());

            if (localFilename.endsWith(".emb") && TextUtils.isEmpty(MmexApplication.getApp().getPassword())) {
                Timber.w("Cannot sync .emb database: password is missing.");
                sendMessage(outMessenger, SyncServiceMessage.ERROR);
                return;
            }

            try {
                // Execute action.
                switch (action) {
                    case SyncConstants.INTENT_ACTION_DOWNLOAD:
                        storage.pullDatabase(currentDb);
                        sendMessage(outMessenger, SyncServiceMessage.DOWNLOAD_COMPLETE);
                        break;
                    case SyncConstants.INTENT_ACTION_UPLOAD:
                        sendMessage(outMessenger, storage.pushDatabase(currentDb)
                                ? SyncServiceMessage.UPLOAD_COMPLETE : SyncServiceMessage.ERROR);
                        break;
                    case SyncConstants.INTENT_ACTION_STARTUP_SYNC:
                    case SyncConstants.INTENT_ACTION_SYNC:
                        triggerSync(outMessenger, localFile, prefMergeOnSync,
                                SyncConstants.INTENT_ACTION_STARTUP_SYNC.equals(action));
                        break;
                    default:
                        break;
                }
            } catch (SQLiteNotADatabaseException e) {
                Timber.e(e, "Database error during sync: invalid password or corrupt file");
                sendMessage(outMessenger, SyncServiceMessage.ERROR);
            } catch (SQLiteException e) {
                Timber.e(e, "SQLite exception during sync");
                sendMessage(outMessenger, SyncServiceMessage.ERROR);
            } catch (Exception e) {
                Timber.e(e, "Error executing sync action: %s", action);
                sendMessage(outMessenger, SyncServiceMessage.ERROR);
            }
        } finally {
            // If we promoted the service to foreground we must call stopForeground;
            // otherwise cancel the fallback notification if we posted one.
            try {
                if (promotedToForeground) {
                    stopForeground(true);
                } else if (mNotificationManager != null) {
                    mNotificationManager.cancel(FOREGROUND_NOTIFICATION_ID);
                }
            } catch (Throwable t) {
                Timber.w(t, "Error while stopping/cleaning up notifications");
            }
            Timber.d("Sync Complete");
        }
    }

    @Override
    public void onDestroy() {
        if (!compositeSubscription.isUnsubscribed()) {
            compositeSubscription.unsubscribe();
        }

        super.onDestroy();
    }

    public static void enqueueWork(Context context, Intent intent) {
        enqueueWork(context, SyncService.class, SyncService.SYNC_JOB_ID, intent);
    }

    private void triggerSync(Messenger outMessenger, File localFile, boolean prefMergeOnSync,
                             boolean startup) throws IOException {
        if (SyncManager.isCloudSyncEnabled()) {
            Timber.d("Starting PocketBase Synchronization");
            PocketBaseSyncEngine engine = new PocketBaseSyncEngine(getApplicationContext());
            boolean success = engine.synchronize();
            if (success) {
                sendMessage(outMessenger, SyncServiceMessage.SYNC_COMPLETE);
            } else {
                PocketBaseClient pbClient = PocketBaseClient.getInstance(getApplicationContext());
                if (!pbClient.isAuthenticated()) {
                    // Start the login activity
                    Intent loginIntent = new Intent(getApplicationContext(), PocketBaseSetupActivity.class);
                    loginIntent.putExtra(PocketBaseSetupActivity.EXTRA_RE_LOGIN, true);
                    loginIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getApplicationContext().startActivity(loginIntent);
                }
                sendMessage(outMessenger, SyncServiceMessage.ERROR);
            }
            return;
        }

        syncDocument(outMessenger, localFile, prefMergeOnSync, startup);
    }

    private void syncDocument(Messenger outMessenger, File localFile, boolean prefMergeOnSync,
                              boolean startup) throws IOException {
        DatabaseMetadata currentDb = this.recentDatabasesProvider.get(localFile.getAbsolutePath());
        FileStorageHelper storage = new FileStorageHelper(getApplicationContext());
        // A document provider can return a stale modification time even after a successful read.
        String remoteHash = storage.pullDatabaseToTmpFile(currentDb);
        if (remoteHash == null) {
            sendMessage(outMessenger, SyncServiceMessage.ERROR);
            return;
        }
        String localHash = DatabaseSyncState.fingerprint(localFile);
        DatabaseSyncState state = DatabaseSyncState.compare(localHash, remoteHash, currentDb.syncedFileHash, startup);
        switch (state) {
            case UNCHANGED:
                if (!localHash.equals(currentDb.syncedFileHash)) {
                    currentDb.syncedFileHash = localHash;
                    recentDatabasesProvider.add(currentDb);
                }
                sendMessage(outMessenger, SyncServiceMessage.FILE_NOT_CHANGED);
                break;
            case UPLOAD_DEFERRED:
                sendMessage(outMessenger, SyncServiceMessage.UPLOAD_DEFERRED);
                break;
            case CONFLICT:
                // A merge also writes back to the provider.
                handleDocumentConflict(outMessenger, currentDb, storage, !startup && prefMergeOnSync);
                break;
            case DOWNLOAD:
                storage.applyStagedDownload(currentDb, remoteHash);
                sendMessage(outMessenger, SyncServiceMessage.DOWNLOAD_COMPLETE);
                break;
            case UPLOAD:
                sendMessage(outMessenger, storage.pushDatabase(currentDb)
                        ? SyncServiceMessage.UPLOAD_COMPLETE : SyncServiceMessage.ERROR);
                break;
            default:
                throw new IllegalStateException("Unexpected document sync state: " + state);
        }
    }

    private void handleDocumentConflict(Messenger outMessenger, DatabaseMetadata currentDb,
                                        FileStorageHelper storage, boolean prefMergeOnSync) {
        // Never auto-merge two different copies without a known common version.
        if (!prefMergeOnSync || currentDb.syncedFileHash == null) {
            sendMessage(outMessenger, SyncServiceMessage.CONFLICT);
            showNotificationForConflict();
            return;
        }

        try {
            DataMerger merger = new DataMerger(outMessenger, getApplicationContext());
            merger.merge(currentDb, storage);
            if (!storage.pushDatabase(currentDb)) {
                sendMessage(outMessenger, SyncServiceMessage.ERROR);
                return;
            }
            sendMessage(outMessenger, SyncServiceMessage.UPLOAD_COMPLETE);
            Intent intent = IntentFactory.getMainActivityNew(getApplicationContext());
            intent.putExtra(MainActivity.EXTRA_SKIP_REMOTE_CHECK, true);
            getApplicationContext().startActivity(intent);
        } catch (Exception e) {
            Timber.e(e, "Could not complete sync");
            sendMessage(outMessenger, SyncServiceMessage.CONFLICT);
            showNotificationForConflict();
        }
    }

    private boolean sendMessage(Messenger outMessenger, SyncServiceMessage message) {
        if (outMessenger == null) return true;

        Message msg = new Message();
        msg.what = message.code;

        try {
            outMessenger.send(msg);
        } catch (Exception e) {
            Timber.e(e, "sending message from the sync service");

            return false;
        }
        return true;
    }

    private void sendStartEvent() {
        // send notification via event bus
        if (EventBus.getDefault().hasSubscriberForEvent(SyncStartingEvent.class)) {
            EventBus.getDefault().post(new SyncStartingEvent());
        }
    }

    private void sendStopEvent() {
        if (EventBus.getDefault().hasSubscriberForEvent(SyncStoppingEvent.class)) {
            EventBus.getDefault().post(new SyncStoppingEvent());
        }
    }

    private void showNotificationUploading() {
        Notification notification = new SyncNotificationFactory(getApplicationContext())
                .getNotificationUploading();

        // send notification, upload starting
        if (notification == null || mNotificationManager == null) return;

        mNotificationManager.notify(SyncConstants.NOTIFICATION_SYNC_IN_PROGRESS, notification);
    }

    private void showNotificationForConflict() {
        Notification notification = new SyncNotificationFactory(getApplicationContext())
                .getNotificationForConflict();

        mNotificationManager.notify(SyncConstants.NOTIFICATION_SYNC_ERROR, notification);
    }
}
