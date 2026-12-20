import { useState, useRef, useEffect } from "react";
import {
  Home,
  Video,
  ShoppingBag,
  Users,
  Gamepad2,
  MessageSquare,
  Bell,
  Search,
  Settings,
  HelpCircle,
  AlertCircle,
  Moon,
  LogOut,
  ChevronRight,
  UserPlus,
} from "lucide-react";
import { useNavigate, useLocation } from "react-router-dom";

import { auth, profile } from "../../api/client";
import { Avatar } from "./Avatar";
import logoImg from "../../assets/logo.png";

interface NavbarProps {
  activeTab: string;
  setActiveTab: (tab: string) => void;
}

const soon = (name: string) => () => alert(`${name}: tính năng sắp có.`);

export function Navbar({ activeTab, setActiveTab }: NavbarProps) {
  const navigate = useNavigate();
  const location = useLocation();

  const { data: me } = profile.useMyProfile();
  const logout = auth.useLogout();

  const displayName = me?.fullName || me?.username || "Người dùng";

  const [userMenuOpen, setUserMenuOpen] = useState(false);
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
    { key: "watch", label: "Phim", icon: Video },
    { key: "shop", label: "Mua sắm", icon: ShoppingBag },
    { key: "groups", label: "Nhóm", icon: Users },
    { key: "games", label: "Trò chơi", icon: Gamepad2 },
  ];

  const currentTab = location.pathname.startsWith("/friends")
    ? "friends"
    : activeTab;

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
      onClick: soon("Màn hình"),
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
              onClick={() =>
                tab.key === "home"
                  ? handleGoHome()
                  : tab.path
                    ? navigate(tab.path)
                    : setActiveTab(tab.key)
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
        <button
          onClick={soon("Thông báo")}
          className="w-10 h-10 bg-gray-200 rounded-full flex items-center justify-center hover:bg-gray-300 transition"
          aria-label="Thông báo"
        >
          <Bell className="w-5 h-5 text-gray-800" />
        </button>

        <button
          onClick={soon("Tin nhắn")}
          className="w-10 h-10 bg-gray-200 rounded-full flex items-center justify-center hover:bg-gray-300 transition"
          aria-label="Tin nhắn"
        >
          <MessageSquare className="w-5 h-5 text-gray-800" />
        </button>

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
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
