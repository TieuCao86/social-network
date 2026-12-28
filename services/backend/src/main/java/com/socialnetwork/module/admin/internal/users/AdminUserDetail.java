package com.socialnetwork.module.admin.internal.users;

import java.time.LocalDate;

/** Chi tiết 1 tài khoản cho admin: thông tin + số liệu hoạt động */
public record AdminUserDetail(
        AdminUserRow user,
        long posts, long comments, long messagesSent, long friends,
        long reportsAgainst, long reportsOpenAgainst,
        LocalDate lastActiveDay
) {}
