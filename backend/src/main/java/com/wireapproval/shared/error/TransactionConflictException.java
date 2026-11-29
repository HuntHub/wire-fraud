package com.wireapproval.shared.error;

public class TransactionConflictException extends RuntimeException {
    public TransactionConflictException(Throwable cause) {
        super("DynamoDB rejected a concurrent write to the same wire.", cause);
    }
}
