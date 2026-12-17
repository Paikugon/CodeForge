import type { TestCase } from "./testcase";
import type { Page } from "./page";
import type { Tag } from "./tag";

export const problemStatuses = [
  "DRAFT",
  "PENDING_REVIEW",
  "PUBLISHED",
  "REJECTED",
  "DISABLED",
] as const;

export type ProblemStatus = (typeof problemStatuses)[number];

export type Problem = {
  id: number;
  title: string;
  createdById: number | null;
  createdBy: string | null;
  slug: string;
  timeLimitMs: number;
  memoryLimitMb: number;
  difficulty: "EASY" | "MEDIUM" | "HARD";
  tags: Tag[];
  acceptedSubmissionCount: number;
  judgedSubmissionCount: number;
  acceptanceRate: number | null;
  status: ProblemStatus;
  createdAt: string;
  updatedAt: string;
};

export type ProblemPage = Page<Problem>;

export type ProblemDetail = {
  classroomId?: number;
  id: number;
  revisionOf?: number;
  title: string;
  createdBy: string | null;
  slug: string;
  difficulty: "EASY" | "MEDIUM" | "HARD";
  description: string;
  tags: Tag[];
  timeLimitMs: number;
  memoryLimitMb: number;
  spjEnabled?: boolean;
  spjSource?: string;
  status: ProblemStatus;
  reviewNote?: string;
  reviewToken?: string;
  acceptedSubmissionCount: number;
  judgedSubmissionCount: number;
  acceptanceRate: number | null;
  createdAt: string;
  updatedAt: string;
  testCases: TestCase[];
};
