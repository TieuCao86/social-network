import { Alert, StyleSheet, View } from "react-native";

import { profile } from "../../api/client";
import { session } from "../../auth/session";
import { ProfileView } from "../../components/profile/ProfileView";
import { GradientButton } from "../../components/ui/GradientButton";
import { useAuth } from "../../hooks/useAuth";

export default function ProfileScreen() {
  const { useLogout } = useAuth();
  const logout = useLogout();

  const { data, isLoading, refetch, isRefetching } = profile.useMyProfile();

  const doLogout = async () => {
    try {
      await logout.mutateAsync((await session.getRefreshToken()) ?? undefined);
    } catch {
      // Server lỗi vẫn đăng xuất phía client
    } finally {
      await session.signOut();
    }
  };

  const confirmLogout = () =>
    Alert.alert("Đăng xuất", "Bạn có chắc muốn đăng xuất?", [
      { text: "Hủy", style: "cancel" },
      { text: "Đăng xuất", style: "destructive", onPress: doLogout },
    ]);

  return (
    <ProfileView
      data={data}
      isLoading={isLoading}
      refreshing={isRefetching}
      onRefresh={refetch}
      footer={
        <View style={styles.footer}>
          <GradientButton isLoading={logout.isPending} onPress={confirmLogout}>
            Đăng xuất
          </GradientButton>
        </View>
      }
    />
  );
}

const styles = StyleSheet.create({
  footer: { marginTop: 24 },
});