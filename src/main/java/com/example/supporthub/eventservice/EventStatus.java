package com.example.supporthub.eventservice;

/**
 * Event Status
 */
public enum EventStatus {
    PENDING, // Waiting to be processed
    PROCESSING, // Currently being processed
    COMPLETED, // Successfully processed
    FAILED // Failed after max retries
}
