package com.money.manager.ex.core.docstorage;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.nio.file.Files;

import com.google.common.hash.Hashing;
import com.google.common.hash.HashingOutputStream;
import com.google.common.io.ByteStreams;
import com.money.manager.ex.home.DatabaseMetadata;
import com.money.manager.ex.utils.MmxDatabaseUtils;
import com.money.manager.ex.utils.MmxDate;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.StandardCopyOption;
import java.util.Date;
import java.util.concurrent.CompletableFuture;

import timber.log.Timber;

/**
 * Functions to assist with selecting database file.
 */
public class FileStorageHelper {

    // TODO: evaluate usage of application/x-sqlite3
    public static final String DATABASE_MIME_TYPE = "application/octet-stream";

    private final Context _host;

    public FileStorageHelper(Context host) {
        _host = host;
    }

    public Context getContext() {
        return _host;
    }

    public static Intent buildOpenFileIntent() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        return intent;
    }

    public static Intent buildCreateFileIntent() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(DATABASE_MIME_TYPE);
        // set default file name as your_data_<creationDateAndTime>.mmb
        String creationDateAndTime = new MmxDate().toString("yyyyMMdd_HHmmss");
        intent.putExtra(Intent.EXTRA_TITLE, "your_data_" + creationDateAndTime + ".mmb");

        return intent;
    }

    /**
     * Open the selected database file from Storage Access Framework.
    * @param activityResultData the intent received by the activity result callback after the file
     *                           is selected in the picker.
     */
    public DatabaseMetadata selectDatabase(Intent activityResultData) {
        Uri docUri = getDatabaseUriFromProvider(activityResultData);
        if (docUri == null) return null;
        DocFileMetadata fileMetadata = DocFileMetadata.fromUri(_host, docUri);
        DatabaseMetadata metadata = DatabaseMetadata.fromDocFileMetadata(_host, fileMetadata);

        pullDatabase(metadata);

        return metadata;
    }

    public DatabaseMetadata createDatabase(Intent activityResultData) {
        Uri docUri = getDatabaseUriFromProvider(activityResultData);
        if (docUri == null) return null;
        DocFileMetadata fileMetadata = DocFileMetadata.fromUri(_host, docUri);

        // During creation if user select a file that already exists file name will be in form
        // fileMetadata.Name = "<existing file name with extention> (1)"
        // this cause subsequent issue becouse filename has no .mmb or emb extension
        // see https://issuetracker.google.com/issues/37136466
        if (fileMetadata.Name == null || !(fileMetadata.Name.endsWith(".mmb") || fileMetadata.Name.endsWith(".emb"))) {
            AlertDialog.Builder alertDialog = new AlertDialog.Builder(_host);
            alertDialog.setTitle("Invalid file name")
                    .setMessage("Please select unique filename or use Open")
                    .setPositiveButton(android.R.string.ok, null);
            alertDialog.show();
            return null;
        }

        DatabaseMetadata metadata = DatabaseMetadata.fromDocFileMetadata(_host, fileMetadata);

        pullDatabase(metadata);

        return metadata;
    }

    /*
        Private area
     */
    /**
     * Copies the remote database locally and updates the metadata.
     * @param metadata Database file metadata.
     */
    public void pullDatabase(DatabaseMetadata metadata) {
        // copy the contents into a local database file.
        Uri uri = Uri.parse(metadata.remotePath);
        try {
            metadata.syncedFileHash = this.downloadDatabase(uri, metadata.localPath);
        } catch (Exception e) {
            Timber.e(e);
            return;
        }

        recordDownload(metadata);
    }

    public void applyStagedDownload(DatabaseMetadata metadata, String remoteHash) throws IOException {
        Files.move(new File(metadata.getTmpFilePath()).toPath(), new File(metadata.localPath).toPath(),
                StandardCopyOption.REPLACE_EXISTING);
        metadata.syncedFileHash = remoteHash;
        recordDownload(metadata);
    }

    private void recordDownload(DatabaseMetadata metadata) {
        metadata.remoteLastChangedDate = metadata.getRemoteFileModifiedDate(_host).toIsoString();
        // Store the local snapshot timestamp, the time when the file was downloaded.
        metadata.localSnapshotTimestamp = metadata.getLocalFileModifiedDate().toIsoString();

        // store the metadata.
        MmxDatabaseUtils dbUtils = new MmxDatabaseUtils(getContext());

        // issue #1359
        try {
            dbUtils.useDatabase(metadata);
        } catch (Exception e) {
            Timber.e(e);
            try {
                Toast.makeText(getContext(), "Unable to open DB. Not a .mmb file.", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {}
        }
    }

    /**
     * Downloads the remote file into a temporary file.
     *
     * @param metadata Database file metadata.
     * @return Hash of the downloaded bytes, or null on failure.
     */
    public String pullDatabaseToTmpFile(DatabaseMetadata metadata) {
        try {
            return downloadDatabase(Uri.parse(metadata.remotePath), metadata.getTmpFilePath());
        } catch (Exception e) {
            Timber.e(e);
            return null;
        }
    }

    /**
     * Pushes the local file to the document provider and updates the metadata.
     * @param metadata Database file metadata.
     */
    public boolean pushDatabase(DatabaseMetadata metadata) {
        if (!uploadDatabase(metadata)) {
            return false;
        }

        // Update the modification timestamps, both local and remote.
        MmxDate localLastModifiedMmxDate = metadata.getLocalFileModifiedDate();
        Date localLastModified = localLastModifiedMmxDate.toDate();

        Uri remoteUri = Uri.parse(metadata.remotePath);
        DocFileMetadata remote = DocFileMetadata.fromUri(_host, remoteUri);

        if (remote.lastModified != null && remote.lastModified.getMillis() > 0 && remote.lastModified.toDate().before(localLastModified)) {
            // The metadata has not been updated yet!
            // Solve this problem by polling until new value fetched. (doh!)
            pollNewRemoteTimestamp(metadata);
        } else if (remote.lastModified != null && remote.lastModified.getMillis() > 0) {
            metadata.remoteLastChangedDate = remote.lastModified.toIsoString();
        }
        metadata.localSnapshotTimestamp = localLastModifiedMmxDate.toIsoString();

        saveMetadata(metadata);
        return true;
    }

    /**
     * Push the latest file info to the database manager.
     */
    private void saveMetadata(DatabaseMetadata metadata) {
        MmxDatabaseUtils dbUtils = new MmxDatabaseUtils(getContext());
        dbUtils.useDatabase(metadata);
    }

    /**
     * Retrieves the database file from a document Uri.
     */
    private Uri getDatabaseUriFromProvider(Intent activityResultData) {
        if (activityResultData == null || activityResultData.getData() == null) {
            return null;
        }

        Uri uri = activityResultData.getData();
        //Timber.i("blah", "Uri: " + uri.toString());

        // Take persistable URI permission.
        _host.getContentResolver().takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

        return uri;
    }

    /**
     * Just pushes the given local file to the document provider, using a temporary name.
     */
    private boolean uploadDatabase(DatabaseMetadata metadata) {
        ContentResolver resolver = getContext().getContentResolver();
        MmxDatabaseUtils utils = new MmxDatabaseUtils(getContext());
        MmxDate lastSyncDateBackup = null;
        try {
            lastSyncDateBackup = utils.getLastSyncDate(); // in case the sync fails
            utils.setLastSyncDate(new MmxDate(new Date()));
        } catch (Exception e) {
            Timber.e(e, "Failed to update last sync date in database during upload");
        }
        boolean successfullySynced = false;
        Uri remoteUri = Uri.parse(metadata.remotePath);

        File localFile = new File(metadata.localPath);

        try {
            String uploadedHash;
            try (OutputStream outputStream = resolver.openOutputStream(remoteUri, "rwt")) {
                if (outputStream == null) {
                    throw new FileNotFoundException("Failed to obtain OutputStream for URI: " + remoteUri);
                }
                HashingOutputStream checked = new HashingOutputStream(Hashing.sha256(), outputStream);
                long bytesCopied = Files.copy(localFile.toPath(), checked);
                checked.flush();
                if (bytesCopied != localFile.length()) {
                    throw new IOException("Partial database upload");
                }
                uploadedHash = checked.hash().toString();
            }
            // The provider can still report a write error on close.
            metadata.syncedFileHash = uploadedHash;
            successfullySynced = true;
            resolver.notifyChange(remoteUri, null);
        } catch (FileNotFoundException e) {
            Timber.e(e, "File not found or OutputStream unavailable during upload: %s, URI: %s", metadata.localPath, remoteUri);
        } catch (SecurityException e) {
            Timber.e(e, "SecurityException: Missing or revoked permissions for URI: %s", remoteUri);
        } catch (IOException e) {
            Timber.e(e, "IO error during upload: %s", metadata.localPath);
        } catch (Exception e) {
            Timber.e(e, "Unexpected error during upload: %s", remoteUri);
        } finally {
            if (!successfullySynced && lastSyncDateBackup != null) {
                try {
                    // reset lastSync Date
                    utils.setLastSyncDate(lastSyncDateBackup);
                } catch (Exception e) {
                    Timber.e(e, "Failed to restore last sync date backup");
                }
            }
        }
        return successfullySynced;
    }

    /**
     * Creates a local copy of the database from document storage.
     * @param uri Remote Uri
     * @throws IOException boom
     */
    private String downloadDatabase(Uri uri, String localPath) throws Exception {
        ContentResolver resolver = getContext().getContentResolver();

        // Temporary database file creation
        File tempDatabaseFile = File.createTempFile("database", ".db", getContext().getFilesDir());

        // Use CompletableFuture for async operations
        CompletableFuture<String> downloadTask = CompletableFuture.supplyAsync(() -> {
            try (InputStream is = resolver.openInputStream(uri);
                 OutputStream os = Files.newOutputStream(tempDatabaseFile.toPath())) {
                if (is == null) {
                    throw new IOException("InputStream is null for URI: " + uri);
                }
                HashingOutputStream checked = new HashingOutputStream(Hashing.sha256(), os);
                long bytesCopied = ByteStreams.copy(is, checked);
                Timber.d("Copied %d bytes", bytesCopied);
                return checked.hash().toString();
            } catch (Exception e) {
                Timber.e(e, "Error downloading database");
                throw new RuntimeException(e); // Wrap exception for CompletableFuture
            }
        });

        String downloadedHash;
        try {
            downloadedHash = downloadTask.get();
        } catch ( Exception e ) {
            Timber.e(e, "Error downloading database");
            throw new RuntimeException(e); // propagate
        }

        // Replace the local database with the downloaded version
        File localDatabaseFile = new File(localPath);
        Timber.d("Moving temp file %s to %s", tempDatabaseFile.toPath(), localDatabaseFile.toPath());
        Files.move(tempDatabaseFile.toPath(), localDatabaseFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return downloadedHash;
    }

    private void pollNewRemoteTimestamp(DatabaseMetadata metadata) {
        // poll every n seconds.
        long milliseconds = 2 * 1000;
        final int maxAttempts = 5;

        // Param is optional, to run task on UI thread.
        Handler handler = new Handler(Looper.getMainLooper());
        Runnable runnable = new Runnable() {
            private int attempts = 0;

            @Override
            public void run() {
                attempts++;
                // Fetch the remote metadata until it has reflected the upload.
                Uri uri = Uri.parse(metadata.remotePath);
                DocFileMetadata remote;
                try {
                     remote = DocFileMetadata.fromUri(_host, uri);
                } catch (Exception e) {
                    Timber.e(e, "Error fetching remote metadata");
                    return;
                }
                if (remote.lastModified == null || remote.lastModified.getMillis() <= 0) {
                    Timber.w("Remote metadata unavailable or permission denied, stopping poll.");
                    return;
                }
                Date storedLastChange = metadata.remoteLastChangedDate != null
                        ? MmxDate.fromIso8601(metadata.remoteLastChangedDate).toDate()
                        : null;

                if (remote.lastModified.toDate().equals(storedLastChange)) {
                    if (attempts < maxAttempts) {
                        // repeat
                        Timber.d("fetching the actual remote metadata...");
                        handler.postDelayed(this, milliseconds); // Optional, to repeat the task.
                    } else {
                        Timber.w("Max polling attempts reached for remote metadata.");
                    }
                } else {
                    // got an update. store the latest metadata.
                    metadata.remoteLastChangedDate = remote.lastModified.toIsoString();
                    saveMetadata(metadata);
                    Timber.d("The remote file updated at %s", remote.lastModified.toIsoString());
                    // do not poll further.
                }
            }
        };
        // Trigger the first run.
        handler.postDelayed(runnable, milliseconds);

        // Stop a repeating task like this.
        //handler.removeCallbacks(runnable);
    }
}
