package com.money.manager.ex.core.docstorage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import com.google.common.hash.Hashing;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static com.money.manager.ex.core.docstorage.DatabaseSyncState.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DatabaseSyncStateTest {
    @Rule public TemporaryFolder files = new TemporaryFolder();

    @Test public void downloadWhenOnlyRemoteContentChangedDespiteStaleTimestamp() throws IOException {
        File local = files.newFile("local.emb");
        File remote = files.newFile("remote.emb");
        Files.write(local.toPath(), new byte[] {1, 2, 3});
        String snapshot = fingerprint(local);
        Files.write(remote.toPath(), new byte[] {1, 2, 4});
        assertTrue(remote.setLastModified(local.lastModified() - 60000));
        assertEquals(DOWNLOAD, compare(fingerprint(local), fingerprint(remote), snapshot, true));
    }

    @Test public void startupCannotDistinguishCachedBytesFromAnUnchangedRemote() throws IOException {
        assertEquals(UPLOAD_DEFERRED, compare("opened", "old", "old", true));
        assertEquals(CONFLICT, compare("opened", "new", "old", true));
        assertEquals(CONFLICT, compare("opened", "new", null, true));
        assertEquals(UNCHANGED, compare("old", "old", "old", true));
    }

    @Test public void manualSyncCanStillUploadALocalEdit() throws IOException {
        assertEquals(UPLOAD_DEFERRED, compare("edited", "old", "old", true));
        assertEquals(UPLOAD, compare("edited", "old", "old", false));
    }

    @Test public void unchangedContentDoesNotTriggerAnUpload() throws IOException {
        assertEquals(UNCHANGED, compare("A", "A", "A", false));
        assertEquals(UNCHANGED, compare("B", "B", "A", false));
        assertEquals(UNCHANGED, compare("B", "B", null, false));
    }

    @Test public void uploadOnlyWhenRemoteStillMatchesSnapshot() throws IOException {
        assertEquals(CONFLICT, compare("B", "C", "A", false));
        assertEquals(CONFLICT, compare("B", "C", null, false));
        String empty = Hashing.sha256().hashBytes(new byte[0]).toString();
        assertEquals(UPLOAD, compare("B", empty, empty, false));
        assertEquals(UPLOAD_DEFERRED, compare("B", empty, empty, true));
    }

    @Test(expected = IOException.class) public void rejectUnexpectedEmptyDownload() throws IOException {
        compare("A", Hashing.sha256().hashBytes(new byte[0]).toString(), "A", true);
    }

    @Test(expected = IOException.class) public void rejectEmptyCopy() throws IOException {
        fingerprint(files.newFile("empty.emb"));
    }
}
