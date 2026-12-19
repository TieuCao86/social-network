import { Image, StyleSheet, Text, View } from "react-native";

import logoImg from "../../../assets/logo.png";

/** Logo dùng chung với web: biểu tượng CH + chữ ConnectHub */
export function BrandLogo({ size = 34 }: { size?: number }) {
  return (
    <View style={s.row}>
      <Image source={logoImg} style={{ width: size, height: size }} resizeMode="contain" />
      <Text style={[s.text, { fontSize: size * 0.75 }]} numberOfLines={1}>
        Connect<Text style={s.accent}>Hub</Text>
      </Text>
    </View>
  );
}

const s = StyleSheet.create({
  row: { flexDirection: "row", alignItems: "center", gap: 6, flexShrink: 1 },
  text: { fontWeight: "800", color: "#0d9488", letterSpacing: -0.8 },
  accent: { color: "#0f766e" },
});