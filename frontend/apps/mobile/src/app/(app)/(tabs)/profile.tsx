import { ActivityIndicator, StyleSheet, Text, View } from "react-native";

import { session } from "../../../auth/session";
import { GradientButton } from "../../../components/ui/GradientButton";
import { useAuth } from "../../../hooks/useAuth";

export default function ProfileScreen() {
  const { useMe, useLogout } = useAuth();
  const { data: user, isLoading } = useMe();
  const logout = useLogout();

  const handleLogout = async () => {
    try {
      await logout.mutateAsync();
    } catch {
      // Server lỗi vẫn đăng xuất phía client
    } finally {
      await session.signOut();
    }
  };

  return (
    <View style={styles.container}>
      {isLoading ? (
        <ActivityIndicator color="#0d9488" />
      ) : (
        <View style={styles.info}>
          <Text style={styles.name}>
            {user?.username ?? "Người dùng"}
          </Text>
        </View>
      )}

      <GradientButton isLoading={logout.isPending} onPress={handleLogout}>
        Đăng xuất
      </GradientButton>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: "center",
    gap: 24,
    padding: 24,
    backgroundColor: "#F8FAFC",
  },
  info: { alignItems: "center", gap: 4 },
  name: { fontSize: 20, fontWeight: "700", color: "#1e293b" },
  sub: { fontSize: 14, color: "#64748b" },
});
