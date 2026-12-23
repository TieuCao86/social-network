export const queryKeys = {
  auth: {
    all: ["auth"] as const,

    me: () => [...queryKeys.auth.all, "me"] as const,
  },

  users: {
    all: ["users"] as const,

    detail: (userId: string) =>
      [...queryKeys.users.all, "detail", userId] as const,

    profile: (username: string) =>
      [...queryKeys.users.all, "profile", username] as const,
  },

  relationships: {
    all: ["relationships"] as const,
    detail: (userId: string) =>
      [...queryKeys.relationships.all, "detail", userId] as const,
    lists: () => [...queryKeys.relationships.all, "list"] as const,
    list: (kind: string) =>
      [...queryKeys.relationships.all, "list", kind] as const,
    suggestions: () => [...queryKeys.relationships.all, "suggestions"] as const,
  },

  posts: {
    all: ["posts"] as const,

    lists: () => [...queryKeys.posts.all, "list"] as const,

    list: (params?: Record<string, any>) =>
      [...queryKeys.posts.lists(), { params }] as const,

    detail: (postId: string) =>
      [...queryKeys.posts.all, "detail", postId] as const,

    userPosts: (userId: string) =>
      [...queryKeys.posts.all, "user", userId] as const,

    feed: () => [...queryKeys.posts.all, "feed"] as const,

    discover: () => [...queryKeys.posts.all, "discover"] as const,
  },

  comments: {
    all: ["comments"] as const,

    byPost: (postId: string, params?: Record<string, unknown>) =>
      params
        ? ([...queryKeys.comments.all, "post", postId, params] as const)
        : ([...queryKeys.comments.all, "post", postId] as const),

    replies: (commentId: string, params?: Record<string, unknown>) =>
      params
        ? ([...queryKeys.comments.all, "reply", commentId, params] as const)
        : ([...queryKeys.comments.all, "reply", commentId] as const),

    countByPost: (postId: string) =>
      [...queryKeys.comments.all, "post", postId, "count"] as const,

    countReplies: (commentId: string) =>
      [...queryKeys.comments.all, "reply", commentId, "count"] as const,
  },

  reactions: {
    all: ["reactions"] as const,

    byPost: (postId: string) =>
      [...queryKeys.reactions.all, "post", postId] as const,

    byComment: (commentId: string) =>
      [...queryKeys.reactions.all, "comment", commentId] as const,
  },

  profiles: {
    all: ["profiles"] as const,
    me: () => [...queryKeys.profiles.all, "me"] as const,
    detail: (userId: string) =>
      [...queryKeys.profiles.all, "detail", userId] as const,
  },

  search: {
    users: (q: string) => ["search", "users", q] as const,
  },

  notifications: {
    all: ["notifications"] as const,
    list: () => [...queryKeys.notifications.all, "list"] as const,
    unread: () => [...queryKeys.notifications.all, "unread"] as const,
  },
};
