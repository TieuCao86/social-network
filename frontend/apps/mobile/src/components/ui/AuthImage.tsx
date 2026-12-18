// apps/mobile/src/components/ui/AuthImage.tsx
import { useEffect, useState } from "react";
import { Image, View, type ImageProps, type StyleProp, type ViewStyle } from "react-native";
import { toAbsoluteUrl } from "@social/shared";

import { API_URL } from "../../api/client";
import { session } from "../../auth/session";

type Props = Omit<ImageProps, "source"> & {
  /** Đường dẫn từ backend, ví dụ "/api/files/{id}". null/undefined = chưa có ảnh */
  path?: string | null;
};

/**
 * GET /api/files/{id} cần đăng nhập, mà <Image> không đi qua axios
 * → tự gắn header Authorization.
 * Chưa có ảnh hoặc tải lỗi → hiện khối màu nền (style của chính ảnh).
 */
export function AuthImage({ path, style, ...rest }: Props) {
  const [token, setToken] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  const uri = toAbsoluteUrl(API_URL, path);

  useEffect(() => {
    let alive = true;
    setFailed(false);
    session.getAccessToken().then((t) => {
      if (alive) setToken(t);
    });
    return () => {
      alive = false;
    };
  }, [path]);

  if (!uri || !token || failed) {
    return <View style={style as StyleProp<ViewStyle>} />;
  }

  return (
    <Image
      {...rest}
      style={style}
      source={{ uri, headers: { Authorization: `Bearer ${token}` } }}
      onError={() => setFailed(true)}
      resizeMode={rest.resizeMode ?? "cover"}
    />
  );
}