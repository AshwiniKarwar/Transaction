package com.example.transaction.service;

import com.example.transaction.dto.TransactionRequest;
import com.example.transaction.entity.Transaction;
import com.example.transaction.repository.TransactionRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public Transaction save(TransactionRequest request) {
        if (request.fromAccount().equals(request.toAccount())) {
            throw new IllegalArgumentException("From and to accounts must be different");
        }

        Transaction transaction = new Transaction();
        transaction.setFromAccount(request.fromAccount());
        transaction.setToAccount(request.toAccount());
        transaction.setAmount(request.amount());
        transaction.setStatus("COMPLETED");
        transaction.setCreatedAt(Instant.now());
        return transactionRepository.save(transaction);
    }

    public Transaction getById(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + id));
    }

    public List<Transaction> getAll() {
        return transactionRepository.findAll();
    }
}
