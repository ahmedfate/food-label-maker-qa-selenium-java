package com.ahmedreda.flm.reporting;

/** Keep failure type and code location, never a Selenium message that may contain private input. */
public final class SafeFailure {
    /** Utility class: use describe to create a safe failure summary. */
    private SafeFailure() {}

    /** Carries only an already-sanitized description; it does NOT keep the original Throwable as a cause. */
    public static final class SanitizedAssertion extends AssertionError {
        private final String safeDescription;

        /** Keep a safe summary of the error without its original message or cause. */
        public SanitizedAssertion(Throwable original) {
            super(describe(original));
            safeDescription = getMessage();
        }
    }

    /** Return the error type and our code location, excluding private error messages. */
    public static String describe(Throwable error) {
        if (error == null) {
            return "Unknown failure (no exception available)";
        }
        if (error instanceof SanitizedAssertion sanitized) {
            return sanitized.safeDescription;
        }
        String type = error.getClass().getSimpleName().replaceAll("[^A-Za-z0-9_$]", "");
        for (StackTraceElement frame : error.getStackTrace()) {
            // Application frames point the maintainer to our code, not Selenium internals.
            if (frame.getClassName().startsWith("com.ahmedreda.flm.")) {
                return type + " at " + frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber();
            }
        }
        return type + " (no application stack frame)";
    }
}
