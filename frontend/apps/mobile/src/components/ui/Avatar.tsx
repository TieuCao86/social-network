import { useEffect, useState } from "react";
import { Image, Text, View, type StyleProp, type ViewStyle } from "react-native";
import { avatarColorOf, initialsOf, toAbsoluteUrl } from "@social/shared";

import { API_URL } from "../../api/client";
import { session } from "../../auth/session";

type Props = {
  /** "/api/files/{id}"; null/undefined = chưa có ảnh */
  path?: string | null;
  name?: string | null;
  size?: number;
  style?: StyleProp<ViewStyle>;
};

export function Avatar({ path, name, size = 40, style }: Props) {
  const uri = toAbsoluteUrl(API_URL, path);
  const [token, setToken] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    setFailed(false);
    if (!uri) return;
    let alive = true;
    session.getAccessToken().then((t) => {
      if (alive) setToken(t);
    });
    return () => {
      alive = false;
    };
  }, [uri]);

  const box = { width: size, height: size, borderRadius: size / 2 };

  if (uri && token && !failed) {
    return (
      <Image
        source={{ uri, headers: { Authorization: `Bearer ${token}` } }}
        onError={() => setFailed(true)}
        style={[box, { backgroundColor: "#e2e8f0" }, style as never]}
      />
    );
  }

  return (
    <View
      style={[
        box,
        { backgroundColor: avatarColorOf(name), alignItems: "center", justifyContent: "center" },
        style,
      ]}
    >
      <Text style={{ color: "#fff", fontWeight: "700", fontSize: size * 0.4 }}>{initialsOf(name)}</Text>
    </View>
  );
}