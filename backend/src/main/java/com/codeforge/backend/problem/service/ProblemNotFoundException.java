package com.codeforge.backend.problem.service;

public class ProblemNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;


    public ProblemNotFoundException(Long id) {
        super("CODE_PROBLEM_NOT_FOUND");
    }
}
