// src/components/profile/EditProfileModal.tsx
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  profileSchema, toUpdateProfileRequest, getErrorMessage,
  type ProfileFormData, type ProfileResponse,
} from "@social/shared";
import { profile } from "../../api/client";
import { ChangeImageButton } from "./ChangeImageButton";
import { toast } from "../ui/toast";

export function EditProfileModal({ data, onClose }: { data: ProfileResponse; onClose: () => void }) {
  const update = profile.useUpdateProfile();

  const { register, handleSubmit, formState: { errors, isDirty } } = useForm<ProfileFormData>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      fullName: data.fullName ?? "",
      bio: data.bio ?? "",
      website: data.website ?? "",
      location: data.location ?? "",
      birthDate: data.birthDate ?? "",
    },
  });

  const onSubmit = async (values: ProfileFormData) => {
    try {
      await update.mutateAsync(toUpdateProfileRequest(values));
      onClose();
    } catch (err) {
      toast.error(getErrorMessage(err))
    }
  };

  const field = (name: keyof ProfileFormData, label: string, type = "text") => (
    <label className="block">
      <span className="text-sm font-medium text-gray-700">{label}</span>
      <input type={type} {...register(name)} className="mt-1 w-full rounded-md border px-3 py-2" />
      {errors[name] && <span className="text-sm text-red-600">{errors[name]?.message}</span>}
    </label>
  );

  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/50">
      <form onSubmit={handleSubmit(onSubmit)} className="w-full max-w-lg space-y-4 rounded-xl bg-white p-6">
        <h2 className="text-xl font-bold">Chỉnh sửa trang cá nhân</h2>

        <div className="flex gap-2">
          <ChangeImageButton kind="avatar" label="Đổi ảnh đại diện" />
          <ChangeImageButton kind="cover" label="Đổi ảnh bìa" />
        </div>

        {field("fullName", "Họ tên")}
        <label className="block">
          <span className="text-sm font-medium text-gray-700">Tiểu sử</span>
          <textarea rows={3} {...register("bio")} className="mt-1 w-full rounded-md border px-3 py-2" />
          {errors.bio && <span className="text-sm text-red-600">{errors.bio.message}</span>}
        </label>
        {field("website", "Website")}
        {field("location", "Nơi sống")}
        {field("birthDate", "Ngày sinh", "date")}

        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="rounded-md px-4 py-2 hover:bg-gray-100">Hủy</button>
          <button type="submit" disabled={!isDirty || update.isPending} className="rounded-md bg-teal-600 px-4 py-2 text-white disabled:opacity-50">
            {update.isPending ? "Đang lưu…" : "Lưu"}
          </button>
        </div>
      </form>
    </div>
  );
}