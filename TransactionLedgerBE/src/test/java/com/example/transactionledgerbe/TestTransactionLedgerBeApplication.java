package com.example.transactionledgerbe;

import org.springframework.boot.SpringApplication;

public class TestTransactionLedgerBeApplication {

    public static void main(String[] args) {
        SpringApplication.from(TransactionLedgerBeApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
 