package com.socialnetwork.module.user.api;

import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;

/**
 * Thao tác ghi trên tài khoản mà module khác được phép gọi.
 */
public interface UserAccountApi {

    UserResponse register(UserCreateRequest request);
}
