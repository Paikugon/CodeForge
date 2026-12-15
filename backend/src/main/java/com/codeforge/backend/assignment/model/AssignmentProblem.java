package com.codeforge.backend.assignment.model;

import jakarta.persistence.*;

@Entity
@Table(name = "assignment_problems", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"assignment_id", "problem_id"}),
        @UniqueConstraint(columnNames = {"assignment_id", "order_index"})})
public class AssignmentProblem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "assignment_id", nullable = false)
    private long assignmentId;
    @Column(name = "problem_id", nullable = false)
    private long problemId;
    @Column(name = "order_index", nullable = false)
    private int orderIndex;
    private int points;

    protected AssignmentProblem() {}

    public AssignmentProblem(long assignmentId, long problemId, int orderIndex, int points) {
        this.assignmentId = assignmentId;
        this.problemId = problemId;
        this.orderIndex = orderIndex;
        this.points = points;
    }

    public Long getId() { return id; }
    public long getProblemId() { return problemId; }
    public int getPoints() { return points; }
}
