import { useRef } from "react";

export function Splitter({
  vertical,
  value,
  change,
  label,
}: {
  vertical?: boolean;
  value: number;
  change: (n: number) => void;
  label: string;
}) {
  const start = useRef({ position: 0, value: 0, size: 1 });
  const clamp = (n: number) =>
    change(Math.min(70, Math.max(30, Math.round(n))));
  return (
    <div
      className="ws-split"
      role="separator"
      tabIndex={0}
      aria-label={label}
      aria-orientation={vertical ? "vertical" : "horizontal"}
      aria-valuemin={30}
      aria-valuemax={70}
      aria-valuenow={value}
      onKeyDown={(e) => {
        const keys = vertical
          ? ["ArrowLeft", "ArrowRight"]
          : ["ArrowUp", "ArrowDown"];
        if (keys.includes(e.key)) {
          e.preventDefault();
          clamp(value + (e.key === keys[0] ? -3 : 3));
        }
      }}
      onPointerDown={(e) => {
        const rect = e.currentTarget.parentElement!.getBoundingClientRect();
        start.current = {
          position: vertical ? e.clientX : e.clientY,
          value,
          size: vertical ? rect.width : rect.height,
        };
        e.currentTarget.setPointerCapture(e.pointerId);
      }}
      onPointerMove={(e) => {
        if (!e.currentTarget.hasPointerCapture(e.pointerId)) return;
        const origin = start.current;
        clamp(
          origin.value +
            (100 * ((vertical ? e.clientX : e.clientY) - origin.position)) /
              origin.size,
        );
      }}
    />
  );
}
