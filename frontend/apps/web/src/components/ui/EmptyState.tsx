import type { ReactNode } from "react";
import type { LucideIcon } from "lucide-react";

type Props = { icon: LucideIcon; title: string; text: string; action?: ReactNode };

export function EmptyState({ icon: Icon, title, text, action }: Props) {
  return (
    <div className="flex flex-col items-center rounded-lg bg-white px-6 py-14 text-center shadow-sm">
      <div className="mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-teal-50 text-teal-700">
        <Icon className="h-7 w-7" aria-hidden />
      </div>
      <p className="text-[17px] font-semibold text-gray-900">{title}</p>
      <p className="mt-1 max-w-sm text-[15px] text-gray-500">{text}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export const btnPrimarySm =
  "rounded-md bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500 focus-visible:ring-offset-2 disabled:opacity-50";
export const btnSecondarySm =
  "rounded-md bg-gray-200 px-4 py-2 text-sm font-semibold text-gray-800 hover:bg-gray-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500";