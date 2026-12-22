package com.codeforge.backend.submission.service;

import com.codeforge.backend.submission.model.Submission;

/** Field visibility after the repository has authorized access to the submission. */
record SubmissionVisibilityPolicy(boolean source, boolean judgeError, boolean failedTest) {
    enum Viewer { OWNER, CLASS_STAFF, PUBLIC }

    static SubmissionVisibilityPolicy forViewer(Submission submission, Viewer viewer) {
        boolean privileged = switch (submission.getContext()) {
            case PRACTICE -> viewer == Viewer.OWNER;
            case ASSIGNMENT -> viewer == Viewer.OWNER || viewer == Viewer.CLASS_STAFF;
        };
        return new SubmissionVisibilityPolicy(privileged, privileged, privileged);
    }
}
