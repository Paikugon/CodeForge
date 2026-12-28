import type { Submission } from "./submission";

export type Classroom = {
  id: number;
  name: string;
  description: string;
  coverUrl: string;
  capacity: number;
  joinPolicy: string;
  visibility: string;
  leaderboard: string;
  status: string;
  myRole?: string;
  joinPending?: boolean;
};

export type ClassroomMember = {
  userId: number;
  username: string;
  role: string;
  state: string;
};

export type Assignment = {
  serverTime?: string;
  id: number;
  classroomId: number;
  title: string;
  status: string;
  description: string;
  opensAt: string;
  dueAt: string;
  closesAt: string;
  allowLate: boolean;
  maxAttempts: number;
  languages: string[];
  recipientIds: number[];
  problems: { problemId: number; title: string; points: number }[];
  totalPoints: number;
};

export type ClassroomInvite = {
  id: number;
  code: string;
  targetUserId: number;
  uses: number;
  maxUses: number;
  expiresAt: string;
  revoked: boolean;
};

export type Score = {
  title: string;
  points: number;
  maxPoints: number;
  status?: string;
  usedAttempts?: number;
  acceptedLate?: boolean;
};

export type ClassroomGrade = {
  userId: number;
  username: string;
  points: number;
  maxPoints: number;
  submissions: number;
  problems?: Score[];

  rank?: number;
  solved: number;
};

export type ClassGradeRow = Pick<
  ClassroomGrade,
  "userId" | "username" | "points" | "maxPoints" | "submissions"
> & {
  completed: number;
  assignments: {
    assignmentId: number;
    title: string;
    points: number;
    maxPoints: number;
    completed: boolean;
    submissions: number;
  }[];
};

export type ClassroomStatistics = {
  students: number;
  completed: number;
  submissions: number;
  notSubmitted: number;
  averagePoints?: number;
  completionRate?: number;
  problems?: {
    problemId: number;
    title: string;
    solved: number;
    acceptanceRate: number | null;
  }[];
};

export type ClassroomSubmission = Pick<
  Submission,
  | "id"
  | "userId"
  | "username"
  | "problemId"
  | "language"
  | "status"
  | "verdict"
  | "executionTimeMs"
  | "memoryUsedKb"
  | "createdAt"
> & {
  assignmentProblemId: number;
  late: boolean;
  attemptNumber: number;
  assignmentId: number;
};

export type AssignmentProgress = {
  problems: { problemId: number; usedAttempts: number; pending: number }[];
};

export type AdmissionResponse = { classroomId: number; state: string };

export type DirectInvite = { id: number; classroomId: number; code: string };

export type JoinRequest = { id: number; username: string; createdAt: string };

export type ProblemChoice = { id: number; title: string };

export type ClassroomProblem = {
  id: number;
  title: string;
  status: string;
  createdById: number;
};

export type ClassroomAuditEntry = {
  id: number;
  actorId: number;
  action: string;
  targetId: number;
  createdAt: string;
};
