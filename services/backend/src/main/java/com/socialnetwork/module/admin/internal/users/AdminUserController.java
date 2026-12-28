package com.socialnetwork.module.admin.internal.users;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.user.api.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** /api/admin/** đã giới hạn ROLE_ADMIN trong SecurityConfig */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@Tag(name = "Admin - Users", description = "Tìm, khoá / mở khoá, đổi vai trò người dùng")
public class AdminUserController {

    private final AdminUserService service;

    public record BanRequest(Integer days, @Size(max = 500, message = "Lý do tối đa 500 ký tự") String reason) {}

    public record RoleRequest(@NotNull UserRole role) {}

    @Operation(summary = "Tìm người dùng theo username, tên, email, số điện thoại; lọc theo trạng thái / vai trò")
    @GetMapping
    public ApiResponse<Page<AdminUserRow>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.search(q, status, role, page, size));
    }

    @Operation(summary = "Chi tiết tài khoản + số liệu hoạt động")
    @GetMapping("/{userId}")
    public ApiResponse<AdminUserDetail> detail(@PathVariable UUID userId) {
        return ApiResponse.success(service.detail(userId));
    }

    @Operation(summary = "Khoá tài khoản. days bỏ trống = vĩnh viễn. Người bị khoá bị đăng xuất khỏi mọi thiết bị.")
    @PostMapping("/{userId}/ban")
    public ApiResponse<Void> ban(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable UUID userId,
                                 @Valid @RequestBody BanRequest req) {
        service.ban(requireUser(admin), userId, req.days(), req.reason());
        return ApiResponse.success("Đã khoá tài khoản", null);
    }

    @Operation(summary = "Mở khoá tài khoản")
    @PostMapping("/{userId}/unban")
    public ApiResponse<Void> unban(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable UUID userId) {
        service.unban(requireUser(admin), userId);
        return ApiResponse.success("Đã mở khoá tài khoản", null);
    }

    @Operation(summary = "Đổi vai trò (USER / MODERATOR / ADMIN). Người đó cần đăng nhập lại để nhận quyền mới.")
    @PatchMapping("/{userId}/role")
    public ApiResponse<Void> role(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable UUID userId,
                                  @Valid @RequestBody RoleRequest req) {
        service.changeRole(requireUser(admin), userId, req.role());
        return ApiResponse.success("Đã đổi vai trò", null);
    }

    private static UUID requireUser(CustomUserDetails u) {
        if (u == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return u.getUserId();
    }
}
