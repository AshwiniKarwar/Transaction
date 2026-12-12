package com.example.transaction.repository;

import com.example.transaction.entity.Transaction;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class TransactionRepository {

    private static final TypeReference<List<Transaction>> TRANSACTION_LIST = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;
    private final Path storagePath;
    private List<Transaction> transactions = new ArrayList<>();

    public TransactionRepository(
            ObjectMapper objectMapper,
            @Value("${app.transaction-file:./data/transactions.json}") String storageFile
    ) {
        this.objectMapper = objectMapper;
        this.storagePath = Path.of(storageFile).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void loadFromDisk() {
        if (Files.notExists(storagePath)) {
            persist(transactions);
            return;
        }

        try {
            List<Transaction> loaded = objectMapper.readValue(storagePath.toFile(), TRANSACTION_LIST);
            if (loaded == null) {
                throw new IllegalStateException("Transaction JSON file must contain a JSON array: " + storagePath);
            }
            transactions = new ArrayList<>(loaded);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read transaction data from " + storagePath, exception);
        }
    }

    public synchronized Transaction save(Transaction transaction) {
        long nextId = transactions.stream()
                .map(Transaction::getId)
                .filter(id -> id != null)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
        transaction.setId(nextId);

        List<Transaction> updated = new ArrayList<>(transactions);
        updated.add(transaction);
        persist(updated);
        transactions = updated;
        return transaction;
    }

    public synchronized Optional<Transaction> findById(Long id) {
        return transactions.stream()
                .filter(transaction -> id.equals(transaction.getId()))
                .findFirst();
    }

    public synchronized List<Transaction> findAll() {
        return List.copyOf(transactions);
    }

    private void persist(List<Transaction> updatedTransactions) {
        Path parent = storagePath.getParent();
        Path temporaryFile = null;
        try {
            Files.createDirectories(parent);
            temporaryFile = Files.createTempFile(parent, "transactions-", ".tmp");
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(temporaryFile.toFile(), updatedTransactions);
            try {
                Files.move(temporaryFile, storagePath, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, storagePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw new IllegalStateException("Could not save transaction data to " + storagePath, exception);
        }
    }
}
