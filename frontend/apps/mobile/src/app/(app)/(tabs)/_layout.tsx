import { Feather } from "@expo/vector-icons";
import { Tabs } from "expo-router";
import type { ComponentProps } from "react";

type IconName = ComponentProps<typeof Feather>["name"];

const ACTIVE = "#0d9488";
const INACTIVE = "#94a3b8";

function tabIcon(name: IconName) {
  return ({ color, size }: { color: string; size: number }) => (
    <Feather name={name} color={color} size={size} />
  );
}

export default function TabsLayout() {
  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: ACTIVE,
        tabBarInactiveTintColor: INACTIVE,
        headerTitleStyle: { fontWeight: "700", color: "#0f766e" },
      }}
    >
      <Tabs.Screen
        name="feed"
        options={{ title: "Bảng tin", tabBarIcon: tabIcon("home") }}
      />
      <Tabs.Screen
        name="search"
        options={{ title: "Tìm kiếm", tabBarIcon: tabIcon("search") }}
      />
      <Tabs.Screen
        name="notifications"
        options={{ title: "Thông báo", tabBarIcon: tabIcon("bell") }}
      />
      <Tabs.Screen
        name="profile"
        options={{ title: "Cá nhân", tabBarIcon: tabIcon("user") }}
      />
    </Tabs>
  );
}
