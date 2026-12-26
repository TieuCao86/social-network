import { useEffect, useMemo, useRef, useState } from "react";

/**
 * Biểu đồ đường SVG gọn nhẹ (không thêm thư viện): lưới mờ, 1 trục y,
 * di chuột hiện đường dóng + giá trị từng series. Màu lấy từ biến CSS --viz-1..3 (đổi theo chế độ tối).
 */
export interface Series {
  label: string;
  /** "1" | "2" | "3" → var(--viz-1..3) */
  slot: "1" | "2" | "3";
  values: number[];
}

interface Props {
  title: string;
  series: Series[];
  /** Nhãn trục x cho từng điểm (cùng độ dài với values) */
  labels: string[];
  /** Nhãn đầy đủ trong tooltip (mặc định = labels) */
  tooltipLabels?: string[];
  format?: (v: number) => string;
  height?: number;
  /** Đường mức tham chiếu, ví dụ giới hạn RAM */
  reference?: { value: number; label: string };
  emptyText?: string;
}

const PAD = { top: 12, right: 12, bottom: 26, left: 48 };

/** Bước chia trục tròn trịa (1, 2, 5 × 10^k) để nhãn không bị lẻ */
function niceStep(raw: number) {
  if (raw <= 0) return 1;
  const p = Math.pow(10, Math.floor(Math.log10(raw)));
  const n = raw / p;
  return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10) * p;
}

const TICKS = 4;

export function LineChart({ title, series, labels, tooltipLabels, format = (v) => String(Math.round(v)), height = 200, reference, emptyText }: Props) {
  const wrapRef = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(600);
  const [hover, setHover] = useState<number | null>(null);

  useEffect(() => {
    const el = wrapRef.current;
    if (!el) return;
    const ro = new ResizeObserver(([e]) => setWidth(Math.max(240, e.contentRect.width)));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const n = labels.length;
  const step = useMemo(() => {
    const m = Math.max(0, reference?.value ?? 0, ...series.flatMap((s) => s.values));
    return niceStep((m * 1.05) / TICKS);
  }, [series, reference]);
  const maxV = step * TICKS;

  const plotW = width - PAD.left - PAD.right;
  const plotH = height - PAD.top - PAD.bottom;
  const x = (i: number) => PAD.left + (n <= 1 ? plotW / 2 : (i / (n - 1)) * plotW);
  const y = (v: number) => PAD.top + plotH - (v / maxV) * plotH;

  const ticks = Array.from({ length: TICKS + 1 }, (_, i) => i * step);
  const xTickEvery = Math.max(1, Math.ceil(n / Math.max(2, Math.floor(plotW / 90))));
  const empty = n === 0 || series.every((s) => s.values.every((v) => v === 0));

  const onMove = (e: React.PointerEvent<SVGRectElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const px = e.clientX - rect.left;
    const i = n <= 1 ? 0 : Math.round((px / rect.width) * (n - 1));
    setHover(Math.max(0, Math.min(n - 1, i)));
  };

  return (
    <figure className="rounded-xl bg-white p-4 shadow-sm">
      <figcaption className="mb-2 flex flex-wrap items-center justify-between gap-2">
        <span className="text-sm font-semibold text-gray-900">{title}</span>
        {series.length > 1 && (
          <span className="flex flex-wrap gap-3 text-xs text-gray-600">
            {series.map((s) => (
              <span key={s.label} className="flex items-center gap-1.5">
                <span className="h-0.5 w-4 rounded-full" style={{ background: `var(--viz-${s.slot})` }} />
                {s.label}
              </span>
            ))}
          </span>
        )}
      </figcaption>

      <div ref={wrapRef} className="relative" style={{ height }}>
        {n === 0 ? (
          <p className="flex h-full items-center justify-center text-sm text-gray-500">{emptyText ?? "Chưa có dữ liệu trong khoảng này."}</p>
        ) : (
          <svg width={width} height={height} role="img" aria-label={title} className="block overflow-visible">
            {ticks.map((t) => (
              <g key={t}>
                <line x1={PAD.left} x2={width - PAD.right} y1={y(t)} y2={y(t)} stroke="var(--viz-grid)" strokeWidth={1} />
                <text x={PAD.left - 8} y={y(t)} dy="0.32em" textAnchor="end" fontSize={11} fill="var(--viz-axis)">{format(t)}</text>
              </g>
            ))}
            {labels.map((l, i) =>
              i % xTickEvery === 0 ? (
                <text key={i} x={x(i)} y={height - 8} textAnchor="middle" fontSize={11} fill="var(--viz-axis)">{l}</text>
              ) : null,
            )}

            {reference && reference.value > 0 && (
              <g>
                <line x1={PAD.left} x2={width - PAD.right} y1={y(reference.value)} y2={y(reference.value)}
                  stroke="var(--viz-axis)" strokeDasharray="4 4" strokeWidth={1} />
                <text x={width - PAD.right} y={y(reference.value) - 4} textAnchor="end" fontSize={11} fill="var(--viz-axis)">{reference.label}</text>
              </g>
            )}

            {series.map((s) => {
              const d = s.values.map((v, i) => `${i === 0 ? "M" : "L"}${x(i).toFixed(1)},${y(v).toFixed(1)}`).join(" ");
              return (
                <g key={s.label}>
                  {series.length === 1 && (
                    <path d={`${d} L${x(n - 1)},${y(0)} L${x(0)},${y(0)} Z`} fill={`var(--viz-${s.slot})`} opacity={0.1} />
                  )}
                  <path d={d} fill="none" stroke={`var(--viz-${s.slot})`} strokeWidth={2} strokeLinejoin="round" strokeLinecap="round" />
                </g>
              );
            })}

            {hover !== null && (
              <g pointerEvents="none">
                <line x1={x(hover)} x2={x(hover)} y1={PAD.top} y2={PAD.top + plotH} stroke="var(--viz-axis)" strokeWidth={1} />
                {series.map((s) => (
                  <circle key={s.label} cx={x(hover)} cy={y(s.values[hover] ?? 0)} r={4}
                    fill={`var(--viz-${s.slot})`} stroke="var(--viz-surface)" strokeWidth={2} />
                ))}
              </g>
            )}

            <rect x={PAD.left} y={PAD.top} width={Math.max(1, plotW)} height={plotH} fill="transparent"
              onPointerMove={onMove} onPointerLeave={() => setHover(null)} />
          </svg>
        )}

        {hover !== null && n > 0 && (
          <div
            className="pointer-events-none absolute top-0 z-10 min-w-[140px] rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs shadow-lg"
            style={{ left: Math.min(Math.max(x(hover) + 12, 0), width - 170) }}
          >
            <p className="mb-1 font-semibold text-gray-900">{(tooltipLabels ?? labels)[hover]}</p>
            {series.map((s) => (
              <p key={s.label} className="flex items-center justify-between gap-3 text-gray-700">
                <span className="flex items-center gap-1.5">
                  <span className="h-2 w-2 rounded-full" style={{ background: `var(--viz-${s.slot})` }} />
                  {s.label}
                </span>
                <span className="font-semibold tabular-nums text-gray-900">{format(s.values[hover] ?? 0)}</span>
              </p>
            ))}
          </div>
        )}
        {empty && n > 0 && <p className="sr-only">Toàn bộ giá trị bằng 0.</p>}
      </div>
    </figure>
  );
}
