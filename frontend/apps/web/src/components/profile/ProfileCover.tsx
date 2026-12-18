import { toAbsoluteUrl } from "@social/shared";
import { API_URL } from "../../api/client";
import { ChangeImageButton } from "./ChangeImageButton";

export function ProfileCover({ coverUrl, editable }: { coverUrl?: string; editable: boolean }) {
  const src = toAbsoluteUrl(API_URL, coverUrl);
  return (
    <div className="relative h-64 bg-gray-300 md:h-80">
      {src && <img src={src} alt="Ảnh bìa" className="h-full w-full object-cover" />}
      {editable && (
        <div className="absolute bottom-4 right-4">
          <ChangeImageButton kind="cover" label="Chỉnh sửa ảnh bìa" />
        </div>
      )}
    </div>
  );
}