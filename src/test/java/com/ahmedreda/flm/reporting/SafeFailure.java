package com.ahmedreda.flm.reporting;

/** Useful failure diagnostics without messages, locator values, URLs, sendKeys arguments or raw causes. */
public final class SafeFailure {
    private SafeFailure() {}
    public static final class SanitizedAssertion extends AssertionError {
        private final String safe;
        public SanitizedAssertion(Throwable original) { super(describe(original)); safe = describe(original); }
    }
    public static String describe(Throwable error) {
        if (error instanceof SanitizedAssertion failure) return failure.safe;
        String type = error.getClass().getSimpleName().replaceAll("[^A-Za-z0-9_$]", "");
        for (StackTraceElement frame : error.getStackTrace()) {
            if (frame.getClassName().startsWith("com.ahmedreda.flm.")) {
                return type + " at " + frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber();
            }
        }
        return type + " (no application stack frame)";
    }
}
