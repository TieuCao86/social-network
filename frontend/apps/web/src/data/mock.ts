/**
 * DỮ LIỆU MẪU cho Phim, Chợ, Nhóm, Trò chơi — backend chưa có API.
 * Khi có API: thay từng mảng bằng hook React Query, giữ nguyên kiểu dữ liệu.
 * Trường `image` để trống thì giao diện hiện nền màu + icon (xem components/ui/Thumb).
 */
import {
  Bike,
  BookOpen,
  Car,
  Code2,
  Cpu,
  Crown,
  Dices,
  Gamepad2,
  Lamp,
  Laptop,
  Mountain,
  Music2,
  Plane,
  Puzzle,
  Shirt,
  Smartphone,
  Soup,
  Sprout,
  Tractor,
  WashingMachine,
  Keyboard,
  type LucideIcon,
} from "lucide-react";

type Visual = { image?: string; tone: string; icon: LucideIcon };

// ============================================================
// Phim / Watch
// ============================================================

export type Video = Visual & {
  id: string;
  title: string;
  channel: string;
  views: number;
  duration: string;
  postedAt: string;
};

export const VIDEOS: Video[] = [
  { id: "v1", title: "Vòng quanh Đà Lạt mùa hoa dã quỳ", channel: "Đi Đâu Đó", views: 142_000, duration: "12:48", postedAt: "2 ngày trước", tone: "#b45309", icon: Mountain },
  { id: "v2", title: "Chip AI hoạt động thế nào trong 10 phút", channel: "Công nghệ dễ hiểu", views: 58_300, duration: "10:05", postedAt: "5 ngày trước", tone: "#1d4ed8", icon: Cpu },
  { id: "v3", title: "Bữa cơm nhà 5 món dưới 100 nghìn", channel: "Bếp Nhà Mình", views: 213_000, duration: "8:21", postedAt: "1 tuần trước", tone: "#c2410c", icon: Soup },
  { id: "v4", title: "Học React trong một buổi chiều", channel: "Code cùng Trung", views: 31_700, duration: "45:10", postedAt: "3 ngày trước", tone: "#334155", icon: Code2 },
  { id: "v5", title: "Phượt Hà Giang mùa lúa chín", channel: "Đi Đâu Đó", views: 96_400, duration: "18:02", postedAt: "2 tuần trước", tone: "#15803d", icon: Bike },
  { id: "v6", title: "Acoustic cover các bài hát thập niên 2000", channel: "Góc Nhạc Nhỏ", views: 77_900, duration: "24:30", postedAt: "4 ngày trước", tone: "#7c3aed", icon: Music2 },
  { id: "v7", title: "Săn vé máy bay giá rẻ dịp Tết", channel: "Du lịch tiết kiệm", views: 120_500, duration: "6:44", postedAt: "6 ngày trước", tone: "#0369a1", icon: Plane },
  { id: "v8", title: "Đọc sách nhanh mà vẫn nhớ lâu", channel: "Một Trang Sách", views: 24_100, duration: "11:15", postedAt: "1 ngày trước", tone: "#9f1239", icon: BookOpen },
];

// ============================================================
// Chợ / Marketplace
// ============================================================

export type ProductCategory = "electronics" | "vehicles" | "fashion" | "home";

export type Product = Visual & {
  id: string;
  title: string;
  price: number;
  location: string;
  category: ProductCategory;
};

export const PRODUCTS: Product[] = [
  { id: "p1", title: "Bàn phím cơ 87 phím, switch Brown", price: 1_200_000, location: "Quận 7, TP.HCM", category: "electronics", tone: "#4338ca", icon: Keyboard },
  { id: "p2", title: "iPhone 13 128GB, pin 89%", price: 11_000_000, location: "Thủ Đức, TP.HCM", category: "electronics", tone: "#475569", icon: Smartphone },
  { id: "p3", title: "Đèn bàn LED chống cận", price: 300_000, location: "Gò Vấp, TP.HCM", category: "home", tone: "#a16207", icon: Lamp },
  { id: "p4", title: "Xe đạp thể thao khung nhôm", price: 5_600_000, location: "Bình Thạnh, TP.HCM", category: "vehicles", tone: "#0f766e", icon: Bike },
  { id: "p5", title: "Máy giặt cửa trên 8kg", price: 3_450_000, location: "Tân Bình, TP.HCM", category: "home", tone: "#0e7490", icon: WashingMachine },
  { id: "p6", title: "Laptop văn phòng 14 inch", price: 7_900_000, location: "Quận 10, TP.HCM", category: "electronics", tone: "#1e293b", icon: Laptop },
  { id: "p7", title: "Áo khoác gió unisex, size L", price: 180_000, location: "Quận 3, TP.HCM", category: "fashion", tone: "#be185d", icon: Shirt },
  { id: "p8", title: "Xe máy tay ga 2019, chính chủ", price: 21_500_000, location: "Quận 12, TP.HCM", category: "vehicles", tone: "#b91c1c", icon: Car },
];

// ============================================================
// Nhóm
// ============================================================

export type Group = Visual & {
  id: string;
  name: string;
  members: number;
  postsPerDay: number;
};

export const SUGGESTED_GROUPS: Group[] = [
  { id: "g1", name: "Cộng đồng ReactJS Việt Nam", members: 82_000, postsPerDay: 25, tone: "#0369a1", icon: Code2 },
  { id: "g2", name: "Thiết kế UI/UX", members: 41_000, postsPerDay: 12, tone: "#7c3aed", icon: Lamp },
  { id: "g3", name: "Hội nhiếp ảnh đường phố", members: 23_500, postsPerDay: 9, tone: "#334155", icon: Mountain },
  { id: "g4", name: "Nấu ăn mỗi ngày", members: 156_000, postsPerDay: 60, tone: "#c2410c", icon: Soup },
  { id: "g5", name: "Đọc sách cùng nhau", members: 37_800, postsPerDay: 8, tone: "#9f1239", icon: BookOpen },
];

export const MY_GROUPS: Group[] = [
  { id: "m1", name: "Spring Boot Việt Nam", members: 18_400, postsPerDay: 6, tone: "#15803d", icon: Sprout },
  { id: "m2", name: "Sinh viên CNTT TP.HCM", members: 64_000, postsPerDay: 30, tone: "#1d4ed8", icon: Laptop },
  { id: "m3", name: "Hội phượt xe máy", members: 29_300, postsPerDay: 11, tone: "#b45309", icon: Bike },
];

export type GroupPost = {
  id: string;
  groupId: string;
  author: string;
  postedAt: string;
  content: string;
  likes: number;
  comments: number;
};

export const GROUP_POSTS: GroupPost[] = [
  {
    id: "gp1",
    groupId: "m1",
    author: "Minh Khoa",
    postedAt: "2 giờ trước",
    content: "Mọi người cho mình hỏi: dùng Spring Modulith thì nên tách event theo module hay để chung một package? Dự án mình đang có 6 module.",
    likes: 34,
    comments: 12,
  },
  {
    id: "gp2",
    groupId: "m2",
    author: "Thu Hà",
    postedAt: "5 giờ trước",
    content: "Chia sẻ tài liệu ôn thi cuối kỳ môn Cấu trúc dữ liệu, ai cần thì để lại bình luận nhé.",
    likes: 210,
    comments: 87,
  },
  {
    id: "gp3",
    groupId: "m3",
    author: "Quốc Bảo",
    postedAt: "Hôm qua",
    content: "Cuối tuần này team đi Bảo Lộc, còn 2 chỗ. Xuất phát 5h sáng thứ Bảy ở Ngã tư Hàng Xanh.",
    likes: 56,
    comments: 19,
  },
];

// ============================================================
// Trò chơi
// ============================================================

export type Game = Visual & {
  id: string;
  name: string;
  genre: string;
  players: number;
};

export const FEATURED_GAMES: Game[] = [
  { id: "fg1", name: "Đua xe tốc độ", genre: "Đua xe", players: 120_000, tone: "#b91c1c", icon: Car },
  { id: "fg2", name: "Cờ tướng online", genre: "Trí tuệ", players: 86_000, tone: "#92400e", icon: Crown },
  { id: "fg3", name: "Nông trại vui vẻ", genre: "Mô phỏng", players: 210_000, tone: "#15803d", icon: Tractor },
];

export const QUICK_GAMES: Game[] = [
  { id: "q1", name: "Xếp hình", genre: "Giải đố", players: 45_000, tone: "#7c3aed", icon: Puzzle },
  { id: "q2", name: "Cờ caro", genre: "Trí tuệ", players: 30_200, tone: "#0369a1", icon: Dices },
  { id: "q3", name: "Bắn bóng", genre: "Giải trí", players: 61_800, tone: "#c2410c", icon: Gamepad2 },
  { id: "q4", name: "Đố vui", genre: "Kiến thức", players: 18_900, tone: "#0f766e", icon: BookOpen },
  { id: "q5", name: "Nối hình", genre: "Giải đố", players: 27_400, tone: "#be185d", icon: Puzzle },
  { id: "q6", name: "Bida lỗ", genre: "Thể thao", players: 39_100, tone: "#166534", icon: Dices },
];

export type LeaderboardEntry = { name: string; score: number };

export const LEADERBOARD: LeaderboardEntry[] = [
  { name: "Anh Thư", score: 12_840 },
  { name: "Minh Khoa", score: 11_920 },
  { name: "Thu Hà", score: 10_310 },
  { name: "Quốc Bảo", score: 9_870 },
  { name: "Gia Hân", score: 8_450 },
];

// ============================================================
// Định dạng số kiểu Việt Nam
// ============================================================

const full = new Intl.NumberFormat("vi-VN");
const oneDecimal = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 1 });

/** 950 → "950", 23500 → "23,5K", 1200000 → "1,2 Tr" (cách viết quen thuộc trên mạng xã hội VN) */
export const formatCompact = (n: number) =>
  n >= 1_000_000 ? `${oneDecimal.format(n / 1_000_000)} Tr` : n >= 1_000 ? `${oneDecimal.format(n / 1_000)}K` : full.format(n);
/** 1200000 → "1.200.000 đ" */
export const formatVnd = (n: number) => `${full.format(n)} đ`;
export const formatNumber = (n: number) => full.format(n);