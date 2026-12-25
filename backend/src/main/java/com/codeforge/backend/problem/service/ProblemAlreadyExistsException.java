package com.codeforge.backend.problem.service;

public class ProblemAlreadyExistsException extends RuntimeException {
    private static final long serialVersionUID = 1L;


    public ProblemAlreadyExistsException(String slug) {
        super("CODE_PROBLEM_ALREADY_EXISTS");
    }
}
