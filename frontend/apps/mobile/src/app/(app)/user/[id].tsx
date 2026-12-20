import { useLocalSearchParams, Stack } from "expo-router";

import { profile } from "../../../api/client";
import { ProfileView } from "../../../components/profile/ProfileView";
import { RelationshipActions } from "../../../components/profile/RelationshipActions";

export default function UserProfileScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { data, isLoading, refetch, isRefetching } = profile.useProfile(id);

  return (
    <>
      <Stack.Screen
        options={{
          headerShown: true,
          title: data?.fullName || data?.username || "",
        }}
      />
      <ProfileView
        data={data}
        isLoading={isLoading}
        refreshing={isRefetching}
        onRefresh={refetch}
        actions={
          data && (
            <RelationshipActions
              userId={data.userId}
              name={data.fullName || data.username}
            />
          )
        }
      />
    </>
  );
}
