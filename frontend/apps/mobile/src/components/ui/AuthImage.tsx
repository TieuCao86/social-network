// apps/mobile/src/components/ui/AuthImage.tsx
import { useEffect, useState } from "react";
import {
  Image,
  View,
  type ImageProps,
  type StyleProp,
  type ViewStyle,
} from "react-native";
import { toAbsoluteUrl } from "@social/shared";

import { API_URL } from "../../api/client";
import { session } from "../../auth/session";

// Thêm prop
type Props = Omit<ImageProps, "source"> & {
  path?: string | null;
  /** Hiện thay cho ảnh khi chưa có hoặc tải lỗi */
  fallback?: React.ReactNode;
};

/**
 * GET /api/files/{id} cần đăng nhập, mà <Image> không đi qua axios
 * → tự gắn header Authorization.
 * Chưa có ảnh hoặc tải lỗi → hiện khối màu nền (style của chính ảnh).
 */
export function AuthImage({ path, style, fallback, ...rest }: Props) {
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
    return fallback ? (
      <>{fallback}</>
    ) : (
      <View style={style as StyleProp<ViewStyle>} />
    );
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
