package com.tcrx.domain.model;

public enum JobStatus {
    PENDING,
    READY,
    IN_PROGRESS,
    SUCCEEDED,
    FAILED,
    SUCCEEDED_UNPAID;
    
    public boolean isTerminal() {
        return this == SUCCEEDED || this == FAILED || this == SUCCEEDED_UNPAID;
    }
    
    public boolean isActive() {
        return this == PENDING || this == READY || this == IN_PROGRESS;
    }
    
    public boolean isSuccessful() {
        return this == SUCCEEDED || this == SUCCEEDED_UNPAID;
    }
}