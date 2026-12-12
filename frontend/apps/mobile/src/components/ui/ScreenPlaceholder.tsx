import { Feather } from "@expo/vector-icons";
import type { ComponentProps } from "react";
import { StyleSheet, Text, View } from "react-native";

type Props = {
  icon: ComponentProps<typeof Feather>["name"];
  title: string;
  description?: string;
};

/** Khung tạm cho màn chưa làm */
export function ScreenPlaceholder({ icon, title, description }: Props) {
  return (
    <View style={styles.container}>
      <Feather name={icon} size={40} color="#0d9488" />
      <Text style={styles.title}>{title}</Text>
      {description ? <Text style={styles.desc}>{description}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    padding: 24,
    backgroundColor: "#F8FAFC",
  },
  title: { fontSize: 18, fontWeight: "700", color: "#1e293b" },
  desc: { fontSize: 13, color: "#64748b", textAlign: "center" },
});
