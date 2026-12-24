import { useState } from "react";
import {
  Compass,
  MessageCircle,
  Newspaper,
  Plus,
  ThumbsUp,
  Users,
} from "lucide-react";

import {
  SectionLayout,
  BlockHeader,
  type SideItem,
} from "../components/layout/SectionLayout";
import { Thumb } from "../components/ui/Thumb";
import { Avatar } from "../components/ui/Avatar";
import { btnPrimarySm, btnSecondarySm } from "../components/ui/EmptyState";
import {
  GROUP_POSTS,
  MY_GROUPS,
  SUGGESTED_GROUPS,
  formatCompact,
  type Group,
} from "../data/mock";
import { toast } from "../components/ui/toast";

type Section = "feed" | "discover";

const ITEMS: SideItem<Section>[] = [
  { key: "feed", label: "Bảng tin của bạn", icon: Newspaper },
  { key: "discover", label: "Khám phá", icon: Compass },
];

const soon = () => toast.soon("Tạo nhóm");

export function GroupsPage() {
  const [section, setSection] = useState<Section>("feed");
  const [joined, setJoined] = useState<Set<string>>(new Set());

  const toggleJoin = (id: string) =>
    setJoined((s) => {
      const next = new Set(s);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });

  const myGroups = [
    ...MY_GROUPS,
    ...SUGGESTED_GROUPS.filter((g) => joined.has(g.id)),
  ];

  return (
    <SectionLayout
      title="Nhóm"
      items={ITEMS}
      active={section}
      onSelect={setSection}
      sidebarExtra={
        <>
          <button
            type="button"
            onClick={soon}
            className={`${btnSecondarySm} mb-4 flex w-full items-center justify-center gap-2`}
          >
            <Plus className="h-4 w-4" aria-hidden />
            Tạo nhóm mới
          </button>
          <h2 className="px-2 pb-2 text-[17px] font-semibold text-gray-900">
            Nhóm bạn đã tham gia
          </h2>
          <ul className="space-y-0.5">
            {myGroups.map((g) => (
              <li
                key={g.id}
                className="flex items-center gap-3 rounded-lg px-2 py-2"
              >
                <Thumb
                  alt=""
                  tone={g.tone}
                  icon={g.icon}
                  src={g.image}
                  ratio="aspect-square"
                  className="w-10 shrink-0 rounded-lg"
                />
                <span className="line-clamp-2 text-[15px] font-medium leading-snug text-gray-800">
                  {g.name}
                </span>
              </li>
            ))}
          </ul>
        </>
      }
    >
      {section === "feed" ? (
        <div className="mx-auto max-w-3xl space-y-6">
          <section>
            <BlockHeader
              title="Gợi ý nhóm cho bạn"
              action={
                <button
                  type="button"
                  onClick={() => setSection("discover")}
                  className="text-[15px] font-medium text-teal-700 hover:underline"
                >
                  Xem tất cả
                </button>
              }
            />
            <ul className="-mx-4 flex snap-x gap-3 overflow-x-auto px-4 pb-1 [scrollbar-width:thin] md:mx-0 md:px-0">
              {SUGGESTED_GROUPS.map((g) => (
                <li key={g.id} className="w-56 shrink-0 snap-start">
                  <GroupCard
                    group={g}
                    joined={joined.has(g.id)}
                    onToggle={() => toggleJoin(g.id)}
                  />
                </li>
              ))}
            </ul>
          </section>

          <section className="space-y-4">
            <BlockHeader title="Hoạt động gần đây" />
            {GROUP_POSTS.map((post) => {
              const group = MY_GROUPS.find((g) => g.id === post.groupId)!;
              return (
                <article
                  key={post.id}
                  className="rounded-lg bg-white p-4 shadow-sm"
                >
                  <header className="flex items-center gap-3">
                    <div className="relative">
                      <Thumb
                        alt=""
                        tone={group.tone}
                        icon={group.icon}
                        src={group.image}
                        ratio="aspect-square"
                        className="w-10 rounded-lg"
                      />
                      <Avatar
                        name={post.author}
                        size={22}
                        className="absolute -bottom-1 -right-1 ring-2 ring-white"
                      />
                    </div>
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-gray-900">
                        {group.name}
                      </p>
                      <p className="text-sm text-gray-500">
                        {post.author}, {post.postedAt}
                      </p>
                    </div>
                  </header>
                  <p className="mt-3 whitespace-pre-line text-[15px] leading-relaxed text-gray-800">
                    {post.content}
                  </p>
                  <footer className="mt-3 flex gap-4 border-t border-gray-100 pt-2 text-sm text-gray-500">
                    <span className="flex items-center gap-1.5">
                      <ThumbsUp className="h-4 w-4" aria-hidden /> {post.likes}
                    </span>
                    <span className="flex items-center gap-1.5">
                      <MessageCircle className="h-4 w-4" aria-hidden />{" "}
                      {post.comments} bình luận
                    </span>
                  </footer>
                </article>
              );
            })}
          </section>
        </div>
      ) : (
        <div className="mx-auto max-w-5xl">
          <BlockHeader title="Khám phá nhóm" />
          <ul className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {SUGGESTED_GROUPS.map((g) => (
              <li key={g.id}>
                <GroupCard
                  group={g}
                  joined={joined.has(g.id)}
                  onToggle={() => toggleJoin(g.id)}
                />
              </li>
            ))}
          </ul>
        </div>
      )}
    </SectionLayout>
  );
}

function GroupCard({
  group,
  joined,
  onToggle,
}: {
  group: Group;
  joined: boolean;
  onToggle: () => void;
}) {
  return (
    <article className="flex h-full flex-col overflow-hidden rounded-lg bg-white shadow-sm">
      <Thumb
        alt={group.name}
        tone={group.tone}
        icon={group.icon}
        src={group.image}
        ratio="aspect-[16/9]"
      />
      <div className="flex flex-1 flex-col p-3">
        <h3 className="line-clamp-2 font-semibold leading-snug text-gray-900">
          {group.name}
        </h3>
        <p className="mt-1 flex items-center gap-1.5 text-sm text-gray-500">
          <Users className="h-3.5 w-3.5 shrink-0" aria-hidden />
          {formatCompact(group.members)} thành viên
        </p>
        <p className="text-sm text-gray-500">
          {group.postsPerDay} bài viết mỗi ngày
        </p>
        <button
          type="button"
          aria-pressed={joined}
          onClick={onToggle}
          className={`${joined ? btnSecondarySm : btnPrimarySm} mt-3 w-full`}
        >
          {joined ? "Đã tham gia" : "Tham gia nhóm"}
        </button>
      </div>
    </article>
  );
}
