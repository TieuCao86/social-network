package com.socialnetwork.module.user.api;

/**
 * Cài đặt quyền riêng tư mà module khác cần kiểm tra.
 *
 * @param messagePrivacy EVERYONE | FRIENDS | NOBODY
 */
public record UserPrivacy(String messagePrivacy, boolean searchable, boolean allowTagging) {

    public static final UserPrivacy DEFAULT = new UserPrivacy("EVERYONE", true, true);
}
