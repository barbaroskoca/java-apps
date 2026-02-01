package com.barbaroskoca.featureflagstrategy;

public interface AuditLogger {
    void logChange(String environment, String previousVersion, String newVersion, String action);
}
