import React, { useEffect } from "react";
import { QueryClientProvider } from "@tanstack/react-query";
import { Stack } from "expo-router";
import * as SplashScreen from "expo-splash-screen";

import { queryClient } from "../api/queryClient";
import { session, useSessionStatus } from "../auth/session";

import "../api/networkSetup";
import { OfflineBanner } from "../components/ui/OfflineBanner";

SplashScreen.preventAutoHideAsync();

export default function RootLayout() {
  const status = useSessionStatus();

  useEffect(() => {
    session.bootstrap();
  }, []);

  useEffect(() => {
    if (status !== "loading") {
      SplashScreen.hideAsync();
    }
  }, [status]);

  // Giữ splash cho tới khi biết đã đăng nhập hay chưa
  if (status === "loading") return null;

  return (
    <QueryClientProvider client={queryClient}>
      <Stack screenOptions={{ headerShown: false }}>
        <Stack.Screen name="(auth)" />
        <Stack.Screen name="(app)" />
      </Stack>
      <OfflineBanner />
    </QueryClientProvider>
  );
}
