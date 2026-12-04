package com.codeforge.backend.common.error;

public final class ErrorCode {

    public static final String ACCOUNT_BANNED = "CODE_ACCOUNT_BANNED";
    public static final String ACCOUNT_DISABLED = "CODE_ACCOUNT_DISABLED";
    public static final String AUTHENTICATION_REQUIRED = "CODE_AUTHENTICATION_REQUIRED";
    public static final String FORBIDDEN = "CODE_FORBIDDEN";
    public static final String PROBLEM_SELF_REVIEW_FORBIDDEN = "CODE_PROBLEM_SELF_REVIEW_FORBIDDEN";
    public static final String CURRENT_PASSWORD_INCORRECT = "CODE_CURRENT_PASSWORD_INCORRECT";
    public static final String EMAIL_ALREADY_EXISTS = "CODE_EMAIL_ALREADY_EXISTS";
    public static final String INVALID_EMAIL_OR_PASSWORD = "CODE_INVALID_EMAIL_OR_PASSWORD";
    public static final String INVALID_REQUEST_BODY = "CODE_INVALID_REQUEST_BODY";
    public static final String INVALID_SORT_PROPERTY = "CODE_INVALID_SORT_PROPERTY";
    public static final String INVALID_TOKEN = "CODE_INVALID_TOKEN";
    public static final String INVALID_VALUE = "CODE_INVALID_VALUE";
    public static final String JUDGE_FAILED = "CODE_JUDGE_FAILED";
    public static final String JUDGE_INTERRUPTED = "CODE_JUDGE_INTERRUPTED";
    public static final String JUDGE_QUEUE_FULL = "CODE_JUDGE_QUEUE_FULL";
    public static final String LAST_ACTIVE_ADMIN = "CODE_LAST_ACTIVE_ADMIN";
    public static final String NEW_PASSWORD_MUST_DIFFER = "CODE_NEW_PASSWORD_MUST_DIFFER";
    public static final String PASSWORD_BCRYPT_LIMIT = "CODE_PASSWORD_BCRYPT_LIMIT";
    public static final String PASSWORD_CHANGE_REQUIRED = "CODE_PASSWORD_CHANGE_REQUIRED";
    public static final String PASSWORD_LENGTH_INVALID = "CODE_PASSWORD_LENGTH_INVALID";
    public static final String PROBLEM_ALREADY_EXISTS = "CODE_PROBLEM_ALREADY_EXISTS";
    public static final String PROBLEM_HAS_NO_TEST_CASES = "CODE_PROBLEM_HAS_NO_TEST_CASES";
    public static final String PROBLEM_HAS_SUBMISSIONS = "CODE_PROBLEM_HAS_SUBMISSIONS";
    public static final String PROBLEM_NOT_FOUND = "CODE_PROBLEM_NOT_FOUND";
    public static final String PROBLEM_TEST_CASES_NOT_READY = "CODE_PROBLEM_TEST_CASES_NOT_READY";
    public static final String REQUEST_VALIDATION_FAILED = "CODE_REQUEST_VALIDATION_FAILED";
    public static final String SUBMISSION_NOT_FOUND = "CODE_SUBMISSION_NOT_FOUND";
    public static final String TAG_NOT_FOUND = "CODE_TAG_NOT_FOUND";
    public static final String TEST_CASE_NOT_FOUND = "CODE_TEST_CASE_NOT_FOUND";
    public static final String TEST_CASES_CREATE_ONLY = "CODE_TEST_CASES_CREATE_ONLY";
    public static final String TEST_CASE_ORDER_EXHAUSTED = "CODE_TEST_CASE_ORDER_EXHAUSTED";
    public static final String TEST_CASES_ALREADY_SYNCED = "CODE_TEST_CASES_ALREADY_SYNCED";
    public static final String PUBLISHED_PROBLEM_REQUIRES_TEST_CASE = "CODE_PUBLISHED_PROBLEM_REQUIRES_TEST_CASE";
    public static final String TEST_CASE_SYNC_COOLDOWN = "CODE_TEST_CASE_SYNC_COOLDOWN";
    public static final String TEST_CASE_SYNC_FAILED = "CODE_TEST_CASE_SYNC_FAILED";
    public static final String UNEXPECTED_ERROR = "CODE_UNEXPECTED_ERROR";
    public static final String UNSUPPORTED_LANGUAGE = "CODE_UNSUPPORTED_LANGUAGE";
    public static final String USER_NOT_FOUND = "CODE_USER_NOT_FOUND";
    public static final String USERNAME_ALREADY_EXISTS = "CODE_USERNAME_ALREADY_EXISTS";
    public static final String USERNAME_OR_EMAIL_ALREADY_EXISTS = "CODE_USERNAME_OR_EMAIL_ALREADY_EXISTS";
    public static final String UNKNOWN_ERROR = "CODE_UNKNOWN_ERROR";

    private ErrorCode() {
    }
}
