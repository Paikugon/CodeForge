import { useTranslation } from "react-i18next";
import { Link } from "react-router-dom";
import type { Problem } from "../types/problem";
import type { ReactNode } from "react";
import Table from "./ui/Table";
import TableRow from "./ui/TableRow";

export default function ProblemTable({
  problems,
  footer,
}: {
  problems: Problem[];
  footer?: ReactNode;
}) {
  const { t, i18n } = useTranslation();
  return (
    <Table
      label={t("problems.title")}
      className="problem-table"
      footer={footer}
    >
      <thead>
        <tr>
          <th scope="col">ID</th>
          <th scope="col">{t("problems.name")}</th>
          <th scope="col">{t("problems.creator")}</th>
          <th scope="col">{t("problems.difficulty")}</th>
          <th scope="col">{t("problems.acceptance")}</th>
        </tr>
      </thead>

      <tbody>
        {problems.length === 0 ? (
          <tr>
            <td colSpan={5} className="problem-empty-cell">
              <strong>{t("problems.empty")}</strong>
            </td>
          </tr>
        ) : (
          problems.map((problem) => (
            <TableRow key={problem.id} className="table-link-row">
              <td className="mono">{String(problem.id).padStart(3, "0")}</td>

              <td>
                <Link
                  to={`/problems/${problem.id}`}
                  className="problem-title row-link"
                >
                  {problem.title}
                </Link>

                {problem.tags.length > 0 && (
                  <div className="live-problem-tags">
                    {problem.tags.map((tag) => (
                      <span className="live-problem-tag" key={tag.id}>
                        {tag.name}
                      </span>
                    ))}
                  </div>
                )}
              </td>

              <td>
                {problem.createdById === null ? (
                  "-"
                ) : (
                  <Link to={`/users/${problem.createdById}`}>
                    {problem.createdBy}
                  </Link>
                )}
              </td>

              <td>
                <span className={`badge ${problem.difficulty.toLowerCase()}`}>
                  {t(
                    "problems.difficultyness." +
                      problem.difficulty.toLowerCase(),
                  )}
                </span>
              </td>

              <td
                className="problem-acceptance"
                title={`${problem.acceptedSubmissionCount} AC / ${problem.judgedSubmissionCount}`}
              >
                {problem.acceptanceRate === null
                  ? "-"
                  : `${problem.acceptanceRate.toLocaleString(i18n.language, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}%`}
              </td>
            </TableRow>
          ))
        )}
      </tbody>
    </Table>
  );
}
