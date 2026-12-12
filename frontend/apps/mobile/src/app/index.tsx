import { Redirect } from "expo-router";

import { useSessionStatus } from "../auth/session";

export default function Index() {
  const status = useSessionStatus();
  return <Redirect href={status === "signedIn" ? "/feed" : "/login"} />;
}
