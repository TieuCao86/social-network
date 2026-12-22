import { Feather } from "@expo/vector-icons";
import { Tabs } from "expo-router";
import type { ComponentProps } from "react";
import type { ColorValue } from "react-native";
import { notification } from "../../../api/client";

type IconName = ComponentProps<typeof Feather>["name"];

const ACTIVE = "#0d9488";
const INACTIVE = "#65676b";

function tabIcon(name: IconName) {
  return ({ color, size }: { color: ColorValue; size: number }) => (
    <Feather name={name} color={color} size={size} />
  );
}

export default function TabsLayout() {
  const { data: unread = 0 } = notification.useUnreadCount();

  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: ACTIVE,
        tabBarInactiveTintColor: INACTIVE,
        tabBarLabelStyle: { fontSize: 11, fontWeight: "600" },
        headerTitleStyle: { fontWeight: "800", fontSize: 22, color: "#050505" },
        headerTitleAlign: "left",
        headerShadowVisible: false,
      }}
    >
      <Tabs.Screen
        name="feed"
        options={{
          title: "Trang chủ",
          headerShown: false,
          tabBarIcon: tabIcon("home"),
        }}
      />
      <Tabs.Screen
        name="watch"
        options={{ title: "Phim", tabBarIcon: tabIcon("film") }}
      />
      <Tabs.Screen
        name="groups"
        options={{ title: "Nhóm", tabBarIcon: tabIcon("users") }}
      />
      <Tabs.Screen
        name="notifications"
        options={{
          title: "Thông báo",
          tabBarIcon: tabIcon("bell"),
          tabBarBadge: unread > 0 ? (unread > 99 ? "99+" : unread) : undefined,
          tabBarBadgeStyle: { backgroundColor: "#e41e3f", fontSize: 11 },
        }}
      />
      <Tabs.Screen
        name="menu"
        options={{ title: "Menu", tabBarIcon: tabIcon("menu") }}
      />
    </Tabs>
  );
}
