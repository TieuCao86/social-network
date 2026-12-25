import { useState } from "react";
import { Plus } from "lucide-react";
import { storyBackground, toAbsoluteUrl, type StoryGroupResponse } from "@social/shared";

import { API_URL, profile, story } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { StoryCreator } from "./StoryCreator";
import { StoryViewer } from "./StoryViewer";

const CARD = "bg-white rounded-lg shadow-[0_1px_2px_rgba(0,0,0,0.2)]";

/** Ảnh nền thẻ: tin mới nhất của người đó */
function Cover({ g }: { g: StoryGroupResponse }) {
  const s = g.stories[g.stories.length - 1];
  const url = toAbsoluteUrl(API_URL, s.mediaUrl);
  if (s.mediaType === "IMAGE" && url) {
    return <img src={url} alt="" className="h-full w-full object-cover transition group-hover:scale-105" />;
  }
  if (s.mediaType === "VIDEO" && url) {
    return <video src={url} muted preload="metadata" className="h-full w-full object-cover" />;
  }
  return (
    <div className="flex h-full w-full items-center justify-center p-3 text-center text-sm font-semibold text-white"
      style={{ background: storyBackground(s.background) }}>
      <span className="line-clamp-4">{s.caption}</span>
    </div>
  );
}

export function StoriesRow() {
  const { data: me } = profile.useMyProfile();
  const { data: groups = [] } = story.useStoryFeed();
  const [creating, setCreating] = useState(false);
  const [viewing, setViewing] = useState<number | null>(null);
  const name = me?.fullName || me?.username;

  return (
    <>
      <div className="flex gap-2 overflow-x-auto pb-1 [scrollbar-width:thin]">
        <button
          type="button"
          onClick={() => setCreating(true)}
          className={`${CARD} group flex h-[200px] w-[112px] shrink-0 flex-col overflow-hidden`}
        >
          <div className="flex w-full flex-1 items-center justify-center overflow-hidden bg-teal-50">
            <div className="transition group-hover:scale-105">
              <Avatar path={me?.avatarUrl} name={name} size={72} />
            </div>
          </div>
          <div className="relative flex h-14 w-full items-end justify-center bg-white pb-2">
            <span className="absolute -top-4 left-1/2 flex h-8 w-8 -translate-x-1/2 items-center justify-center rounded-full border-4 border-white bg-teal-600">
              <Plus className="h-4 w-4 text-white" />
            </span>
            <span className="text-xs font-semibold text-gray-800">Tạo tin</span>
          </div>
        </button>

        {groups.map((g, i) => {
          const isMine = g.author.userId === me?.userId;
          const label = isMine ? "Tin của bạn" : g.author.fullName || g.author.username || "Người dùng";
          return (
            <button
              key={g.author.userId}
              type="button"
              onClick={() => setViewing(i)}
              aria-label={`Xem tin của ${label}`}
              className={`${CARD} group relative h-[200px] w-[112px] shrink-0 overflow-hidden`}
            >
              <Cover g={g} />
              <div className="pointer-events-none absolute inset-0 bg-gradient-to-b from-black/40 via-transparent to-black/60" />
              <span className={`absolute left-2 top-2 rounded-full p-[3px] ${g.hasUnseen ? "bg-teal-500" : "bg-white/70"}`}>
                <span className="block rounded-full ring-2 ring-black/20">
                  <Avatar path={g.author.avatarUrl} name={g.author.fullName || g.author.username} size={34} />
                </span>
              </span>
              <span className="absolute inset-x-2 bottom-2 line-clamp-2 text-left text-xs font-semibold text-white drop-shadow">
                {label}
              </span>
            </button>
          );
        })}
      </div>

      {creating && <StoryCreator onClose={() => setCreating(false)} />}
      {viewing !== null && groups[viewing] && (
        <StoryViewer groups={groups} startGroup={viewing} myId={me?.userId} onClose={() => setViewing(null)} />
      )}
    </>
  );
}
