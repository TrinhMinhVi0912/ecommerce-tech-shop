package com.trinhminhvi.techshop.util;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class TransactionalFilesTest {
    @TempDir Path directory;

    @Test
    void oldFileIsDeletedOnlyAfterCommit() throws Exception {
        Path old = Files.writeString(directory.resolve("old.txt"), "old");
        TransactionSynchronizationManager.initSynchronization();
        try {
            TransactionalFiles.deleteAfterCommit(old);
            assertTrue(Files.exists(old));
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertFalse(Files.exists(old));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void newFileIsDeletedOnRollback() throws Exception {
        Path file = Files.writeString(directory.resolve("new.txt"), "new");
        TransactionSynchronizationManager.initSynchronization();
        try {
            TransactionalFiles.deleteOnRollback(file);
            assertTrue(Files.exists(file));
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            assertFalse(Files.exists(file));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
