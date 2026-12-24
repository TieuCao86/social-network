import { useState } from "react";
import { Gamepad2, History, Play, Trophy } from "lucide-react";

import {
  SectionLayout,
  BlockHeader,
  type SideItem,
} from "../components/layout/SectionLayout";
import { Thumb } from "../components/ui/Thumb";
import { Avatar } from "../components/ui/Avatar";
import { EmptyState, btnPrimarySm } from "../components/ui/EmptyState";
import {
  FEATURED_GAMES,
  LEADERBOARD,
  QUICK_GAMES,
  formatCompact,
  formatNumber,
  type Game,
} from "../data/mock";
import { toast } from "../components/ui/toast";

type Section = "play" | "recent";

const ITEMS: SideItem<Section>[] = [
  { key: "play", label: "Chơi ngay", icon: Gamepad2 },
  { key: "recent", label: "Đã chơi gần đây", icon: History },
];

const ALL_GAMES = [...FEATURED_GAMES, ...QUICK_GAMES];

export function GamesPage() {
  const [section, setSection] = useState<Section>("play");
  const [recent, setRecent] = useState<string[]>([]);

  const play = (g: Game) => {
    setRecent((r) => [g.id, ...r.filter((id) => id !== g.id)]);
    toast.soon(g.name);
  };

  return (
    <SectionLayout
      title="Trò chơi"
      items={ITEMS}
      active={section}
      onSelect={setSection}
    >
      {section === "play" ? (
        <div className="mx-auto grid max-w-6xl gap-6 xl:grid-cols-[1fr_300px]">
          <div className="min-w-0 space-y-6">
            {/* Game nổi bật */}
            <section>
              <BlockHeader title="Nổi bật" />
              <ul className="grid gap-3 sm:grid-cols-3">
                {FEATURED_GAMES.map((g) => (
                  <li key={g.id}>
                    <article className="overflow-hidden rounded-lg bg-white shadow-sm">
                      <Thumb
                        alt={g.name}
                        tone={g.tone}
                        icon={g.icon}
                        src={g.image}
                        ratio="aspect-[16/9] sm:aspect-[4/3]"
                      />
                      <div className="flex items-center gap-2 p-3">
                        <div className="min-w-0 flex-1">
                          <h3 className="truncate font-semibold text-gray-900">
                            {g.name}
                          </h3>
                          <p className="text-sm text-gray-500">
                            {formatCompact(g.players)} người chơi
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => play(g)}
                          aria-label={`Chơi ${g.name}`}
                          className={`${btnPrimarySm} flex items-center gap-1.5 px-3`}
                        >
                          <Play
                            className="h-4 w-4"
                            fill="currentColor"
                            aria-hidden
                          />
                          Chơi
                        </button>
                      </div>
                    </article>
                  </li>
                ))}
              </ul>
            </section>

            {/* Chơi nhanh */}
            <section>
              <BlockHeader title="Chơi nhanh" />
              <ul className="grid grid-cols-3 gap-3 sm:grid-cols-4 lg:grid-cols-6">
                {QUICK_GAMES.map((g) => (
                  <li key={g.id}>
                    <button
                      type="button"
                      onClick={() => play(g)}
                      className="group block w-full text-left focus-visible:outline-none"
                    >
                      <Thumb
                        alt={g.name}
                        tone={g.tone}
                        icon={g.icon}
                        src={g.image}
                        ratio="aspect-square"
                        className="rounded-xl group-focus-visible:ring-2 group-focus-visible:ring-teal-500 group-focus-visible:ring-offset-2"
                      />
                      <p className="mt-1.5 truncate text-sm font-semibold text-gray-900 group-hover:underline">
                        {g.name}
                      </p>
                      <p className="truncate text-xs text-gray-500">
                        {g.genre}
                      </p>
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          </div>

          {/* Bảng xếp hạng bạn bè */}
          <aside
            aria-labelledby="leaderboard-title"
            className="h-fit rounded-lg bg-white p-4 shadow-sm"
          >
            <h2
              id="leaderboard-title"
              className="mb-1 flex items-center gap-2 text-lg font-bold text-gray-900"
            >
              <Trophy className="h-5 w-5 text-amber-500" aria-hidden />
              Bảng xếp hạng bạn bè
            </h2>
            <p className="mb-3 text-sm text-gray-500">
              Nông trại vui vẻ, tuần này
            </p>
            <ol className="space-y-1">
              {LEADERBOARD.map((e, i) => (
                <li
                  key={e.name}
                  className="flex items-center gap-3 rounded-lg px-1 py-1.5"
                >
                  <span
                    className={[
                      "w-5 text-center text-sm font-bold tabular-nums",
                      i === 0
                        ? "text-amber-500"
                        : i === 1
                          ? "text-slate-400"
                          : i === 2
                            ? "text-orange-700"
                            : "text-gray-400",
                    ].join(" ")}
                  >
                    {i + 1}
                  </span>
                  <Avatar name={e.name} size={32} />
                  <span className="min-w-0 flex-1 truncate text-[15px] font-medium text-gray-900">
                    {e.name}
                  </span>
                  <span className="text-sm font-semibold tabular-nums text-gray-600">
                    {formatNumber(e.score)}
                  </span>
                </li>
              ))}
            </ol>
          </aside>
        </div>
      ) : recent.length === 0 ? (
        <div className="mx-auto max-w-3xl">
          <EmptyState
            icon={History}
            title="Chưa chơi game nào"
            text="Game bạn mở sẽ được giữ lại ở đây để quay lại nhanh."
            action={
              <button
                type="button"
                className={btnPrimarySm}
                onClick={() => setSection("play")}
              >
                Chọn game
              </button>
            }
          />
        </div>
      ) : (
        <ul className="mx-auto grid max-w-3xl gap-2">
          {recent.map((id) => {
            const g = ALL_GAMES.find((x) => x.id === id)!;
            return (
              <li
                key={id}
                className="flex items-center gap-3 rounded-lg bg-white p-3 shadow-sm"
              >
                <Thumb
                  alt=""
                  tone={g.tone}
                  icon={g.icon}
                  src={g.image}
                  ratio="aspect-square"
                  className="w-14 shrink-0 rounded-lg"
                />
                <div className="min-w-0 flex-1">
                  <p className="truncate font-semibold text-gray-900">
                    {g.name}
                  </p>
                  <p className="text-sm text-gray-500">{g.genre}</p>
                </div>
                <button
                  type="button"
                  onClick={() => play(g)}
                  className={btnPrimarySm}
                >
                  Chơi tiếp
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </SectionLayout>
  );
}
