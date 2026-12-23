import { useMemo, useState } from "react";
import { Bookmark, BookmarkCheck, Clapperboard, Home, Play, Tv } from "lucide-react";

import { SectionLayout, BlockHeader, type SideItem } from "../components/layout/SectionLayout";
import { Thumb } from "../components/ui/Thumb";
import { EmptyState, btnPrimarySm, btnSecondarySm } from "../components/ui/EmptyState";
import { Avatar } from "../components/ui/Avatar";
import { VIDEOS, formatCompact, type Video } from "../data/mock";

type Section = "home" | "saved" | "channels";

const ITEMS: SideItem<Section>[] = [
  { key: "home", label: "Trang chủ", icon: Home },
  { key: "saved", label: "Video đã lưu", icon: Bookmark },
  { key: "channels", label: "Kênh", icon: Tv },
];

export function WatchPage() {
  const [section, setSection] = useState<Section>("home");
  const [currentId, setCurrentId] = useState(VIDEOS[0].id);
  const [saved, setSaved] = useState<Set<string>>(new Set());
  const [following, setFollowing] = useState<Set<string>>(new Set());

  const current = VIDEOS.find((v) => v.id === currentId)!;
  const toggle = (set: Set<string>, id: string) => {
    const next = new Set(set);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    return next;
  };

  const open = (v: Video) => {
    setCurrentId(v.id);
    setSection("home");
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const channels = useMemo(() => [...new Set(VIDEOS.map((v) => v.channel))], []);

  return (
    <SectionLayout title="Phim" items={ITEMS} active={section} onSelect={setSection}>
      {section === "home" && (
        <div className="mx-auto max-w-5xl space-y-6">
          {/* Video đang xem */}
          <article className="overflow-hidden rounded-lg bg-white shadow-sm">
            <Thumb alt={current.title} tone={current.tone} icon={current.icon} src={current.image} hideIcon>
              <div className="absolute inset-0 flex items-center justify-center">
                <span className="flex h-16 w-16 items-center justify-center rounded-full bg-black/50 text-white">
                  <Play className="h-8 w-8 translate-x-0.5" fill="currentColor" aria-hidden />
                </span>
              </div>
              <span className="absolute bottom-3 right-3 rounded bg-black/70 px-2 py-0.5 text-xs font-semibold text-white">
                {current.duration}
              </span>
            </Thumb>

            <div className="flex flex-wrap items-start gap-3 p-4">
              <Avatar name={current.channel} size={40} />
              <div className="min-w-0 flex-1">
                <h2 className="text-lg font-bold leading-snug text-gray-900">{current.title}</h2>
                <p className="text-sm text-gray-500">
                  {current.channel}, {formatCompact(current.views)} lượt xem, {current.postedAt}
                </p>
              </div>
              <div className="flex gap-2">
                <button
                  type="button"
                  aria-pressed={saved.has(current.id)}
                  onClick={() => setSaved((s) => toggle(s, current.id))}
                  className={`${btnSecondarySm} flex items-center gap-2`}
                >
                  {saved.has(current.id) ? (
                    <BookmarkCheck className="h-4 w-4 text-teal-700" aria-hidden />
                  ) : (
                    <Bookmark className="h-4 w-4" aria-hidden />
                  )}
                  {saved.has(current.id) ? "Đã lưu" : "Lưu video"}
                </button>
                <button
                  type="button"
                  aria-pressed={following.has(current.channel)}
                  onClick={() => setFollowing((s) => toggle(s, current.channel))}
                  className={following.has(current.channel) ? btnSecondarySm : btnPrimarySm}
                >
                  {following.has(current.channel) ? "Đang theo dõi" : "Theo dõi"}
                </button>
              </div>
            </div>
          </article>

          <section>
            <BlockHeader title="Video khác" />
            <VideoGrid videos={VIDEOS.filter((v) => v.id !== current.id)} onOpen={open} />
          </section>
        </div>
      )}

      {section === "saved" && (
        <div className="mx-auto max-w-5xl">
          {saved.size === 0 ? (
            <EmptyState
              icon={Bookmark}
              title="Chưa lưu video nào"
              text="Bấm Lưu video bên dưới một video để xem lại sau."
              action={
                <button type="button" className={btnPrimarySm} onClick={() => setSection("home")}>
                  Xem video
                </button>
              }
            />
          ) : (
            <VideoGrid videos={VIDEOS.filter((v) => saved.has(v.id))} onOpen={open} />
          )}
        </div>
      )}

      {section === "channels" && (
        <ul className="mx-auto grid max-w-5xl gap-2 sm:grid-cols-2">
          {channels.map((ch) => {
            const count = VIDEOS.filter((v) => v.channel === ch).length;
            const isFollowing = following.has(ch);
            return (
              <li key={ch} className="flex items-center gap-3 rounded-lg bg-white p-3 shadow-sm">
                <Avatar name={ch} size={48} />
                <div className="min-w-0 flex-1">
                  <p className="truncate font-semibold text-gray-900">{ch}</p>
                  <p className="text-sm text-gray-500">{count} video</p>
                </div>
                <button
                  type="button"
                  aria-pressed={isFollowing}
                  onClick={() => setFollowing((s) => toggle(s, ch))}
                  className={isFollowing ? btnSecondarySm : btnPrimarySm}
                >
                  {isFollowing ? "Đang theo dõi" : "Theo dõi"}
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </SectionLayout>
  );
}

function VideoGrid({ videos, onOpen }: { videos: Video[]; onOpen: (v: Video) => void }) {
  if (videos.length === 0) {
    return <EmptyState icon={Clapperboard} title="Chưa có video" text="Video mới sẽ hiện ở đây." />;
  }
  return (
    <ul className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
      {videos.map((v) => (
        <li key={v.id}>
          <button
            type="button"
            onClick={() => onOpen(v)}
            className="group block w-full overflow-hidden rounded-lg bg-white text-left shadow-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
          >
            <Thumb alt={v.title} tone={v.tone} icon={v.icon} src={v.image}>
              <span className="absolute bottom-2 right-2 rounded bg-black/70 px-1.5 py-0.5 text-xs font-semibold text-white">
                {v.duration}
              </span>
            </Thumb>
            <div className="p-3">
              <p className="line-clamp-2 font-semibold leading-snug text-gray-900 group-hover:underline">{v.title}</p>
              <p className="mt-1 text-sm text-gray-500">
                {v.channel}, {formatCompact(v.views)} lượt xem
              </p>
            </div>
          </button>
        </li>
      ))}
    </ul>
  );
}