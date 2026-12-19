import { useEffect, useState } from "react";
import { avatarColorOf, initialsOf, toAbsoluteUrl } from "@social/shared";

import { API_URL } from "../../api/client";

type Props = {
  path?: string | null;
  name?: string | null;
  size?: number;
  className?: string;
};

export function Avatar({ path, name, size = 40, className = "" }: Props) {
  const [failed, setFailed] = useState(false);
  useEffect(() => setFailed(false), [path]);

  const src = failed ? undefined : toAbsoluteUrl(API_URL, path);
  const style = { width: size, height: size, fontSize: size * 0.4 };

  if (src) {
    return (
      <img
        src={src}
        alt={name ?? ""}
        onError={() => setFailed(true)}
        style={style}
        className={`rounded-full object-cover shrink-0 bg-gray-200 ${className}`}
      />
    );
  }

  return (
    <div
      style={{ ...style, backgroundColor: avatarColorOf(name) }}
      className={`rounded-full shrink-0 flex items-center justify-center text-white font-bold select-none ${className}`}
      aria-label={name ?? ""}
    >
      {initialsOf(name)}
    </div>
  );
}