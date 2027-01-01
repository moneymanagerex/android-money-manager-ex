package com.money.manager.ex.core.docstorage;

import com.google.common.hash.Hashing;
import com.google.common.io.Files;

import java.io.File;
import java.io.IOException;

/** Compare the two copies with the last bytes successfully transferred, not provider timestamps. */
public enum DatabaseSyncState {
    UNCHANGED, DOWNLOAD, UPLOAD, UPLOAD_DEFERRED, CONFLICT;

    private static final String EMPTY_FILE = Hashing.sha256().hashBytes(new byte[0]).toString();

    public static String fingerprint(File database) throws IOException {
        if (database.length() == 0) {
            throw new IOException("Missing or empty database");
        }
        return Files.asByteSource(database).hash(Hashing.sha256()).toString();
    }

    public static DatabaseSyncState compare(String local, String remote, String snapshot,
                                            boolean startup) throws IOException {
        if (local.equals(remote)) return UNCHANGED;
        // On upgrade we cannot tell which copy changed until a common version is known.
        // A provider may return a zero-length stream without reporting an error.
        // It is safe to initialize an empty document only if that was the known snapshot.
        if (remote.equals(EMPTY_FILE) && !remote.equals(snapshot)) {
            throw new IOException("Unexpected empty remote database");
        }
        if (local.equals(snapshot)) return DOWNLOAD;
        // SAF may still serve the cached snapshot while another device has already
        // uploaded a newer copy. Opening the database can itself change local bytes.
        if (remote.equals(snapshot)) return startup ? UPLOAD_DEFERRED : UPLOAD;
        return CONFLICT;
    }
}
