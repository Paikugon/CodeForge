package com.codeforge.backend.submission.service;

import com.codeforge.backend.submission.model.Submission;
import com.codeforge.backend.submission.enums.SubmissionContext;

/** Field visibility after the repository has authorized access to the submission. */
record SubmissionVisibilityPolicy(boolean source, boolean judgeError, boolean failedTest) {
    enum Viewer { OWNER, CLASS_STAFF, PUBLIC }

    static SubmissionVisibilityPolicy forViewer(Submission submission, Viewer viewer) {
        boolean owner = viewer == Viewer.OWNER;
        if (submission.getContext() == SubmissionContext.CONTEST)
            return new SubmissionVisibilityPolicy(owner, false, false);
        boolean privileged = owner || (submission.getContext() == SubmissionContext.ASSIGNMENT
                && viewer == Viewer.CLASS_STAFF);
        return new SubmissionVisibilityPolicy(privileged, privileged, privileged);
    }
}
