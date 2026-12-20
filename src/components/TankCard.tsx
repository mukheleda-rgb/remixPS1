import { useTranslation } from "react-i18next";
import { fmt } from "@/lib/calculations";
import { cn } from "@/lib/utils";

interface Props {
  tank: string;
  level: number | null;
  diff: number | null;
  maxLevel?: number;
  custom?: boolean;
}

export function TankCard({
  tank,
  level,
  diff,
  maxLevel = 1800,
  custom = false,
}: Props) {
  const { t } = useTranslation();

  const pct = level != null ? Math.min(100, Math.max(0, (level / maxLevel) * 100)) : 0;
  const trend = diff == null || diff === 0 ? "flat" : diff > 0 ? "up" : "down";

  return (
    <div
      className={cn(
        "relative flex aspect-square flex-col justify-between overflow-hidden rounded-2xl border bg-card p-2.5 shadow-[var(--shadow-card)] transition-all",
        custom && "border-accent/60 ring-1 ring-accent/30",
      )}
    >
      {/* Visual Fill Layer */}
      <div
        className="absolute inset-x-0 bottom-0 pointer-events-none transition-all duration-500 opacity-20"
        style={{
          height: `${pct}%`,
          backgroundColor: "var(--primary)",
        }}
      />

      {/* Header Info */}
      <div className="flex items-start justify-between relative z-10">
        <div className="min-w-0">
          <div className="flex items-center gap-1">
            <span className="truncate text-xs font-black tracking-tighter text-foreground">
              {tank}
            </span>
            {custom && <span className="text-accent text-[10px]">★</span>}
          </div>
          <div className="text-[9px] font-black text-foreground tabular-nums">
            {pct.toFixed(0)}%
          </div>
        </div>

        <div
          className={cn(
            "rounded-md px-1 py-0.5 text-[8px] font-bold tabular-nums",
            trend === "up" && "bg-success/20 text-success",
            trend === "down" && "bg-destructive/20 text-destructive",
            trend === "flat" && "bg-muted text-muted-foreground",
          )}
        >
          {diff == null ? "" : `${diff > 0 ? "+" : ""}${fmt(diff)}`}
        </div>
      </div>

      {/* Level Center Display */}
      <div className="flex flex-col items-center justify-center py-0.5 relative z-10">
        <div className="text-xl sm:text-2xl font-black tabular-nums leading-none tracking-tighter text-foreground">
          {level != null ? fmt(level) : "—"}
        </div>
        <div className="text-[8px] font-bold text-muted-foreground opacity-70 uppercase tracking-wider mt-0.5">
          {t("common.cm")}
        </div>
      </div>
    </div>
  );
}
