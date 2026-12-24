package com.socialnetwork.module.user.internal.dto.request;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileUpdateRequest {

    @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
    private String fullName;

    @Size(max = 500, message = "Tiểu sử tối đa 500 ký tự")
    private String bio;

    @Size(max = 255, message = "Website tối đa 255 ký tự")
    @Pattern(regexp = "^$|^https?://\\S+$", message = "Website phải bắt đầu bằng http:// hoặc https://")
    private String website;

    @Size(max = 255, message = "Nơi sống tối đa 255 ký tự")
    private String location;

    @Past(message = "Ngày sinh phải ở trong quá khứ")
    private LocalDate birthDate;

    private UUID avatarFileId;

    private UUID coverFileId;
}