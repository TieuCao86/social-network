import { useState, useRef, useEffect } from "react";
import {
  Home,
  Video,
  ShoppingBag,
  Users,
  Gamepad2,
  Search,
  Settings,
  HelpCircle,
  AlertCircle,
  Moon,
  LogOut,
  ChevronRight,
  UserPlus,
  ArrowLeft,
  ShieldCheck,
} from "lucide-react";
import { useNavigate, useLocation } from "react-router-dom";

import { auth, profile } from "../../api/client";
import { Avatar } from "./Avatar";
import logoImg from "../../assets/logo.png";
import { NotificationBell } from "../notification/NotificationBell";
import { toast } from "./toast";
import { MessengerButton } from "../chat/MessengerButton";
import { setTheme, useThemeChoice, type ThemeChoice } from "../../theme";

interface NavbarProps {
  activeTab: string;
  setActiveTab: (tab: string) => void;
}

const soon = (name: string) => () => toast.soon(name);

export function Navbar({ activeTab, setActiveTab }: NavbarProps) {
  const navigate = useNavigate();
  const location = useLocation();

  const { data: me } = profile.useMyProfile();
  const logout = auth.useLogout();
  const { data: account } = auth.useMe();

  const displayName = me?.fullName || me?.username || "Người dùng";

  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [menuPanel, setMenuPanel] = useState<"main" | "display">("main");
  const theme = useThemeChoice();

  // Đóng menu thì lần mở sau về trang chính của menu
  useEffect(() => {
    if (!userMenuOpen) setMenuPanel("main");
  }, [userMenuOpen]);
  const [searchQuery, setSearchQuery] = useState("");
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
        setUserMenuOpen(false);
      }
    }
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  const tabs = [
    { key: "home", label: "Trang chủ", icon: Home, path: "/home" },
    { key: "friends", label: "Bạn bè", icon: UserPlus, path: "/friends" },
    { key: "watch", label: "Phim", icon: Video, path: "/watch" },
    { key: "shop", label: "Chợ", icon: ShoppingBag, path: "/marketplace" },
    { key: "groups", label: "Nhóm", icon: Users, path: "/groups" },
    { key: "games", label: "Trò chơi", icon: Gamepad2, path: "/games" },
  ];

  const currentTab =
    tabs.find((t) => t.key !== "home" && location.pathname.startsWith(t.path))
      ?.key ?? (location.pathname === "/home" ? "home" : activeTab);

  const go = (path: string) => {
    setUserMenuOpen(false);
    navigate(path);
  };

  const handleGoHome = () => {
    setActiveTab("home");
    if (location.pathname === "/" || location.pathname === "/home") {
      window.scrollTo({ top: 0, behavior: "smooth" });
    } else {
      navigate("/home");
    }
  };

  const handleLogout = async () => {
    try {
      await logout.mutateAsync(undefined);
    } catch (error) {
      console.error("Đăng xuất thất bại:", error);
    } finally {
      setUserMenuOpen(false);
      navigate("/login", { replace: true });
    }
  };

  const menuItems = [
    // Chỉ ADMIN thấy mục này
    ...(account?.role === "ADMIN"
      ? [{ icon: ShieldCheck, label: "Trang quản trị", onClick: () => go("/admin"), arrow: true }]
      : []),
    {
      icon: Settings,
      label: "Cài đặt và quyền riêng tư",
      onClick: () => go("/settings"),
      arrow: true,
    },
    {
      icon: HelpCircle,
      label: "Trợ giúp và hỗ trợ",
      onClick: soon("Trợ giúp"),
      arrow: true,
    },
    {
      icon: AlertCircle,
      label: "Báo cáo sự cố",
      onClick: soon("Báo cáo sự cố"),
      arrow: false,
    },
    {
      icon: Moon,
      label: "Màn hình và trợ năng",
      onClick: () => setMenuPanel("display"),
      arrow: true,
    },
  ];

  return (
    <header className="bg-white border-b border-gray-200 px-4 md:px-8 py-2.5 grid grid-cols-3 items-center sticky top-0 z-30 shadow-sm w-full">
      {/* 1. Logo & Tìm kiếm */}
      <div className="flex items-center space-x-4 md:space-x-6 justify-start">
        <div
          className="flex items-center gap-2 cursor-pointer shrink-0"
          onClick={handleGoHome}
        >
          <img
            src={logoImg}
            alt="ConnectHub"
            className="h-10 w-10 object-contain"
          />
          <span className="hidden xl:inline text-2xl font-extrabold tracking-tight text-teal-600">
            Connect<span className="text-teal-800">Hub</span>
          </span>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            const keyword = searchQuery.trim();
            if (keyword) navigate(`/search?q=${encodeURIComponent(keyword)}`);
          }}
          className="relative w-36 sm:w-56 md:w-64"
        >
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-3.5 h-3.5 text-gray-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Tìm kiếm..."
            className="w-full bg-slate-100 pl-8 pr-4 py-1.5 rounded-full text-xs focus:outline-none focus:ring-1 focus:ring-teal-500"
          />
        </form>
      </div>

      {/* 2. Tabs */}
      <nav className="hidden md:flex items-stretch justify-center h-14 -my-2.5">
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = currentTab === tab.key;
          return (
            <button
              key={tab.key}
              title={tab.label}
              aria-label={tab.label}
              aria-current={isActive ? "page" : undefined}
              onClick={() =>
                tab.key === "home" ? handleGoHome() : navigate(tab.path)
              }
              className={`relative w-[110px] flex items-center justify-center transition ${
                isActive
                  ? "text-teal-600"
                  : "text-gray-500 hover:bg-gray-100 rounded-lg my-1"
              }`}
            >
              <Icon className="w-6 h-6" strokeWidth={isActive ? 2.5 : 2} />
              {isActive && (
                <span className="absolute bottom-0 left-0 right-0 h-[3px] bg-teal-600 rounded-t" />
              )}
            </button>
          );
        })}
      </nav>

      {/* 3. Thông báo, Tin nhắn, Avatar */}
      <div className="flex items-center space-x-2 md:space-x-3 justify-end">
        <NotificationBell />

        <MessengerButton />

        <div className="relative" ref={menuRef}>
          <button
            type="button"
            onClick={() => setUserMenuOpen((o) => !o)}
            className="rounded-full ring-1 ring-teal-500 hover:opacity-90 transition"
            aria-label="Tài khoản"
          >
            <Avatar path={me?.avatarUrl} name={displayName} size={40} />
          </button>

          {userMenuOpen && (
            <div className="absolute right-0 top-10 w-80 bg-white rounded-2xl shadow-2xl border border-gray-100 p-3 text-sm z-50">
              {menuPanel === "display" ? (
                <DisplayPanel theme={theme} onBack={() => setMenuPanel("main")} />
              ) : (
              <>
              {/* Thẻ trang cá nhân */}
              <div
                onClick={() => go("/profile")}
                className="bg-white shadow-sm border border-gray-200 rounded-xl p-3 mb-2 hover:bg-gray-50 cursor-pointer transition"
              >
                <div className="flex items-center space-x-3">
                  <Avatar path={me?.avatarUrl} name={displayName} size={40} />
                  <div className="min-w-0">
                    <p className="font-bold text-gray-900 text-sm truncate">
                      {displayName}
                    </p>
                    <p className="text-xs text-gray-500">
                      Xem trang cá nhân của bạn
                    </p>
                  </div>
                </div>
              </div>

              {/* Các mục */}
              <div className="space-y-1 text-gray-700">
                {menuItems.map(({ icon: Icon, label, onClick, arrow }) => (
                  <button
                    key={label}
                    type="button"
                    onClick={onClick}
                    className="w-full flex items-center justify-between p-2 hover:bg-gray-100 rounded-xl transition text-left"
                  >
                    <div className="flex items-center space-x-3">
                      <div className="w-9 h-9 rounded-full bg-gray-200 flex items-center justify-center">
                        <Icon className="w-5 h-5 text-gray-800" />
                      </div>
                      <span className="font-medium text-xs">{label}</span>
                    </div>
                    {arrow && (
                      <ChevronRight className="w-4 h-4 text-gray-500" />
                    )}
                  </button>
                ))}

                <button
                  type="button"
                  onClick={handleLogout}
                  disabled={logout.isPending}
                  className="w-full flex items-center p-2 hover:bg-gray-100 rounded-xl transition disabled:opacity-50"
                >
                  <div className="flex items-center space-x-3">
                    <div className="w-9 h-9 rounded-full bg-gray-200 flex items-center justify-center">
                      <LogOut className="w-5 h-5 text-gray-800" />
                    </div>
                    <span className="font-medium text-xs">
                      {logout.isPending ? "Đang đăng xuất…" : "Đăng xuất"}
                    </span>
                  </div>
                </button>
              </div>

              <hr className="border-gray-100 my-2" />

              <div className="px-2 text-[10px] text-gray-400 leading-relaxed">
                Quyền riêng tư · Điều khoản · Quảng cáo · Cookie · Xem thêm
              </div>
              </>
              )}
            </div>
          )}
        </div>
      </div>
    </header>
  );
}

const THEME_OPTIONS: { value: ThemeChoice; label: string; hint?: string }[] = [
  { value: "light", label: "Tắt" },
  { value: "dark", label: "Bật" },
  { value: "system", label: "Tự động", hint: "Tự đổi theo cài đặt của máy." },
];

/** Trang con "Màn hình và trợ năng" trong menu tài khoản */
function DisplayPanel({ theme, onBack }: { theme: ThemeChoice; onBack: () => void }) {
  return (
    <div>
      <div className="flex items-center gap-2 mb-2">
        <button
          type="button"
          onClick={onBack}
          aria-label="Quay lại"
          className="w-9 h-9 rounded-full hover:bg-gray-100 flex items-center justify-center"
        >
          <ArrowLeft className="w-5 h-5 text-gray-700" />
        </button>
        <h3 className="text-lg font-bold text-gray-900">Màn hình và trợ năng</h3>
      </div>

      <div className="flex gap-3 px-2 py-2">
        <div className="w-9 h-9 shrink-0 rounded-full bg-gray-200 flex items-center justify-center">
          <Moon className="w-5 h-5 text-gray-800" />
        </div>
        <div className="flex-1">
          <p className="font-semibold text-gray-900">Chế độ tối</p>
          <p className="text-xs text-gray-500 mb-2">
            Giảm độ chói của màn hình, dễ nhìn hơn khi trời tối.
          </p>
          <div role="radiogroup" aria-label="Chế độ tối" className="space-y-1">
            {THEME_OPTIONS.map((o) => (
              <label
                key={o.value}
                className="flex items-center justify-between gap-3 rounded-lg px-2 py-2 hover:bg-gray-100 cursor-pointer"
              >
                <span>
                  <span className="block font-medium text-gray-900">{o.label}</span>
                  {o.hint && <span className="block text-xs text-gray-500">{o.hint}</span>}
                </span>
                <input
                  type="radio"
                  name="theme"
                  value={o.value}
                  checked={theme === o.value}
                  onChange={() => setTheme(o.value)}
                  className="h-5 w-5 accent-teal-600"
                />
              </label>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
