import { get } from "../../api";
import { Problem, Waiting } from "../../components";
import { useLoad } from "../../store";
import { AdminNumber } from "./AdminNumber";
import { Gmail } from "./Gmail";
import { LoginChoice } from "./LoginChoice";
import { SocialPages } from "./SocialPages";

export type LoginWays = "BOTH" | "EMAIL" | "MOBILE";
export interface AdminSettings { adminPhone: string; loginWays: LoginWays }

/** The Settings page. Each part of it is a component of its own. */
export function Settings() {
  const { data, error, setData } = useLoad(() => get<AdminSettings>("/admin/settings"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return (
    <div className="settings">
      <LoginChoice value={data.loginWays} change={setData} />
      <Gmail />
      <SocialPages />
      <AdminNumber number={data.adminPhone} change={setData} />
    </div>
  );
}
