package com.codeforge.backend.assignment.dto;

public record LeaderboardEntry(int rank, long userId, String username, long points, long maxPoints, int solved) {}
