package com.latencyscope

/**
 * Metadata that can be associated with a trace for organization and filtering.
 */
data class TraceMetadata(
    /**
     * Optional feature name this trace belongs to (e.g., "search", "checkout").
     */
    val feature: String? = null,
    
    /**
     * Optional action type for categorization (e.g., "navigation", "load", "submit").
     */
    val actionType: String? = null,
    
    /**
     * Custom key-value pairs for additional context.
     * WARNING: Do not include PII or sensitive data in custom tags.
     */
    val customTags: Map<String, String> = emptyMap()
)