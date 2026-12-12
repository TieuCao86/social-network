import { Redirect, Stack } from "expo-router";

import { useSessionStatus } from "../../auth/session";

/** Auth stack: login (sau này thêm register, forgot-password...) */
export default function AuthLayout() {
  const status = useSessionStatus();

  if (status === "signedIn") {
    return <Redirect href="/feed" />;
  }

  return <Stack screenOptions={{ headerShown: false }} />;
}
