import { useTranslation } from "react-i18next";
import { lazy, Suspense, useEffect, useState, useMemo, useRef } from "react";
import { motion, AnimatePresence } from "motion/react";
import { Button } from "@/components/ui/button";
import {
  Download,
  Maximize2,
  X,
  Target,
  Loader2,
  Infinity as InfinityIcon,
  Search,
  ArrowRight,
  PanelLeftClose,
  PanelLeftOpen,
  Plus,
  Minus,
  RotateCcw,
  Workflow,
  Gauge,
  BookOpen,
  Activity,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { downloadUrl } from "@/lib/native-save";
import { hapticFeedback } from "@/lib/haptics";
import { INITIAL_VALVES } from "@/lib/initial-valves";
import { Input } from "@/components/ui/input";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Badge } from "@/components/ui/badge";

const PdfViewer = lazy(() => import("./DiagramPdfViewer"));
const TechnicalGuideViewer = lazy(() => import("./TechnicalGuideViewer"));

type DocTab = "pfd" | "pumping" | "guide" | "simulator";

interface Props {
  initialSearch?: { query: string; id: string } | null;
}

const AREAS = [
  { id: "area_36", page: 1, key: "diagram.area_36" },
  { id: "tanks", page: 2, key: "diagram.tanks_area" },
  { id: "turbines", page: 3, key: "diagram.turbines" },
  { id: "area_37", page: 4, key: "diagram.area_37" },
];

const DOC_URLS: Record<DocTab, string> = {
  pfd: "/assets/aistudio/process-flow-diagram-uniform-A1_2e38b48b.pdf",
  pumping: "/assets/aistudio/PUMPING_SYSTEM_ad6cb1d5.pdf",
  guide: "/assets/aistudio/PS1TechnicalGuide_after_split_44570e30.pdf",
  simulator: "/simulator/PS1-Simulator-RPM.html",
};

const DOC_FILENAMES: Record<DocTab, string> = {
  pfd: "ps1-process-flow-diagram.pdf",
  pumping: "ps1-pumping-system.pdf",
  guide: "ps1-technical-guide.pdf",
  simulator: "PS1-Simulator-RPM.html",
};

export function DiagramPanel({ initialSearch: propInitialSearch }: Props) {
  const { t, i18n } = useTranslation();
  const isRtl = i18n.language === "ar";
  const [activeDoc, setActiveDoc] = useState<DocTab>("pfd");
  const [isWide, setIsWide] = useState(false);
  const [mounted, setMounted] = useState(false);
  const [targetPage, setTargetPage] = useState(1);
  const [isSidebarOpen, setIsSidebarOpen] = useState(true);
  const [sidebarSearch, setSidebarSearch] = useState("");
  const [activeSearch, setActiveSearch] = useState<{ query: string; id: string } | null>(
    propInitialSearch || null,
  );
  const [isPdfSearchOpen, setIsPdfSearchOpen] = useState(false);
  const pdfRef = useRef<any>(null);

  useEffect(() => setMounted(true), []);

  useEffect(() => {
    if (propInitialSearch?.query) {
      setActiveDoc("pfd");
      setActiveSearch(propInitialSearch);
      setIsPdfSearchOpen(true);
    }
  }, [propInitialSearch?.id, propInitialSearch?.query]);

  const currentUrl = useMemo(
    () => (mounted ? new URL(DOC_URLS[activeDoc], window.location.origin).href : DOC_URLS[activeDoc]),
    [activeDoc, mounted],
  );

  const filteredValves = useMemo(() => {
    return INITIAL_VALVES.filter(
      (v) =>
        v.name.toLowerCase().includes(sidebarSearch.toLowerCase()) ||
        v.notes.toLowerCase().includes(sidebarSearch.toLowerCase()) ||
        v.location.toLowerCase().includes(sidebarSearch.toLowerCase()),
    );
  }, [sidebarSearch]);

  const handleEntityClick = (name: string) => {
    hapticFeedback("light");
    setActiveDoc("pfd");
    setActiveSearch({ query: name, id: name });
    setIsPdfSearchOpen(true);
  };

  const handleSwitchDoc = (doc: DocTab) => {
    hapticFeedback("light");
    setActiveDoc(doc);
    setTargetPage(1);
    setIsPdfSearchOpen(false);
    if (doc !== "pfd") {
      setActiveSearch(null);
    }
  };

  return (
    <motion.div
      layout
      className={cn(
        "relative flex flex-col w-full h-[calc(100vh-64px-72px)] sm:h-[calc(100vh-80px-72px)] overflow-hidden transition-all duration-300",
        isWide
          ? "fixed inset-0 z-[100] h-screen bg-background"
          : "bg-slate-50 dark:bg-slate-900/50",
      )}
    >
      {/* Top Section Switcher: PFD / PUMPING SYSTEM / simulator / guide */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b bg-background/95 backdrop-blur px-3 py-2 shrink-0 z-30">
        <div className="flex min-w-0 max-w-full flex-nowrap items-center gap-1.5 overflow-x-auto no-scrollbar">
          <Button
            variant={activeDoc === "pfd" ? "default" : "outline"}
            size="sm"
            onClick={() => handleSwitchDoc("pfd")}
            className="h-8 gap-1.5 text-xs font-bold shrink-0 rounded-xl"
          >
            <Workflow className="h-3.5 w-3.5" />
            <span>{t("diagram.tabPfd")}</span>
          </Button>
          <Button
            variant={activeDoc === "pumping" ? "default" : "outline"}
            size="sm"
            onClick={() => handleSwitchDoc("pumping")}
            className="h-8 gap-1.5 text-xs font-bold shrink-0 rounded-xl"
          >
            <Gauge className="h-3.5 w-3.5" />
            <span>{t("diagram.tabPumping")}</span>
          </Button>
          <Button
            variant={activeDoc === "simulator" ? "default" : "outline"}
            size="sm"
            onClick={() => handleSwitchDoc("simulator")}
            className="h-8 gap-1.5 text-xs font-bold shrink-0 rounded-xl"
            data-testid="pumping-simulator-tab"
            aria-pressed={activeDoc === "simulator"}
          >
            <Activity className="h-3.5 w-3.5" />
            <span>{t("diagram.tabSimulator")}</span>
          </Button>
          <Button
            variant={activeDoc === "guide" ? "default" : "outline"}
            size="sm"
            onClick={() => handleSwitchDoc("guide")}
            className="h-8 gap-1.5 text-xs font-bold shrink-0 rounded-xl"
          >
            <BookOpen className="h-3.5 w-3.5" />
            <span>{t("diagram.tabGuide")}</span>
          </Button>
        </div>

        {/* Quick page jump buttons for Process Flow Diagram */}
        {activeDoc === "pfd" && (
          <div className="flex flex-nowrap items-center gap-1 overflow-x-auto no-scrollbar">
            {AREAS.map((area) => (
              <Button
                key={area.id}
                variant={targetPage === area.page ? "secondary" : "ghost"}
                size="sm"
                onClick={() => {
                  hapticFeedback("light");
                  setTargetPage(area.page);
                }}
                className="h-7 px-2 text-[11px] font-bold shrink-0 rounded-lg"
              >
                {t(area.key)}
              </Button>
            ))}
          </div>
        )}
      </div>

      {/* Main Content Area */}
      {activeDoc === "simulator" ? (
        <div className="flex flex-1 min-h-0 flex-col bg-background overflow-hidden">
          <div className="flex items-center justify-between gap-2 px-3 py-2 border-b shrink-0">
            <span className="text-xs text-muted-foreground">{t("diagram.simulatorNotice")}</span>
            <Button
              variant="outline"
              size="sm"
              className="shrink-0 gap-1.5"
              onClick={() => setIsWide((wide) => !wide)}
              aria-label={isWide ? t("diagram.closeWide") : t("diagram.wideView")}
              data-testid="pumping-simulator-wide"
            >
              {isWide ? <X className="h-4 w-4" /> : <Maximize2 className="h-4 w-4" />}
              {isWide ? t("diagram.closeWide") : t("diagram.wideView")}
            </Button>
          </div>
          <iframe
            src={DOC_URLS.simulator}
            title={t("diagram.tabSimulator")}
            sandbox="allow-scripts"
            referrerPolicy="no-referrer"
            className="block min-h-0 w-full flex-1 border-0"
            data-testid="pumping-simulator-frame"
          />
        </div>
      ) : activeDoc === "guide" ? (
        <div className="flex-1 min-h-0 overflow-hidden">
          {mounted ? (
            <Suspense
              fallback={
                <div className="flex flex-col items-center justify-center h-full gap-4">
                  <Loader2 className="h-10 w-10 animate-spin text-primary" />
                  <p className="text-xs font-bold text-muted-foreground">{t("diagram.loading")}</p>
                </div>
              }
            >
              <TechnicalGuideViewer
                url={currentUrl}
                isWide={isWide}
                onToggleWide={() => setIsWide((w) => !w)}
              />
            </Suspense>
          ) : (
            <div className="flex items-center justify-center h-full">
              <Loader2 className="h-10 w-10 animate-spin text-primary" />
            </div>
          )}
        </div>
      ) : (
        <div className="flex flex-1 min-h-0 w-full relative">
          {/* Smart Index Sidebar - Desktop (only for PFD) */}
          <AnimatePresence>
            {activeDoc === "pfd" && isSidebarOpen && (
              <motion.div
                initial={{ x: isRtl ? 300 : -300, opacity: 0 }}
                animate={{ x: 0, opacity: 1 }}
                exit={{ x: isRtl ? 300 : -300, opacity: 0 }}
                className="hidden xl:flex flex-col w-72 border-l bg-white/80 dark:bg-slate-950/80 backdrop-blur-2xl z-20 shadow-xl relative"
              >
                <div className="p-4 border-b space-y-3">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <InfinityIcon className="h-4 w-4 text-primary" />
                      <span className="text-xs font-black tracking-widest uppercase">
                        {t("diagram.indexTitle", "الفهرس الفني")}
                      </span>
                    </div>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 rounded-lg"
                      onClick={() => setIsSidebarOpen(false)}
                    >
                      <PanelLeftClose className="h-4 w-4" />
                    </Button>
                  </div>

                  <div className="relative">
                    <Search className="absolute right-3 top-2.5 h-4 w-4 text-muted-foreground" />
                    <Input
                      placeholder={t("diagram.filterPlaceholder", "ابحث عن صمام أو معدة...")}
                      className="h-9 pr-9 bg-slate-100/50 dark:bg-slate-800/50 border-none rounded-xl text-xs text-right"
                      value={sidebarSearch}
                      onChange={(e) => setSidebarSearch(e.target.value)}
                    />
                  </div>
                </div>

                <ScrollArea className="flex-1">
                  <div className="p-3 space-y-1">
                    {filteredValves.length > 0 ? (
                      filteredValves.map((valve) => (
                        <button
                          key={valve.id}
                          onClick={() => handleEntityClick(valve.name)}
                          className={cn(
                            "w-full flex flex-col gap-1 p-3 rounded-xl text-right transition-all group",
                            activeSearch?.query === valve.name
                              ? "bg-primary text-white shadow-lg shadow-primary/20"
                              : "hover:bg-primary/5 text-foreground",
                          )}
                        >
                          <div className="flex items-center justify-between">
                            <span
                              className={cn(
                                "text-[10px] font-black tracking-tighter uppercase",
                                activeSearch?.query === valve.name
                                  ? "text-white/70"
                                  : "text-primary",
                              )}
                            >
                              {valve.location}
                            </span>
                            <ArrowRight
                              className={cn(
                                "h-3 w-3 transition-transform group-hover:translate-x-[-4px]",
                                activeSearch?.query === valve.name
                                  ? "text-white"
                                  : "text-muted-foreground",
                              )}
                            />
                          </div>
                          <div className="flex items-center justify-between gap-2">
                            <span className="text-sm font-bold truncate">{valve.name}</span>
                            <Badge
                              variant={activeSearch?.query === valve.name ? "secondary" : "outline"}
                              className="text-[10px] h-5 rounded-md px-1.5 font-mono"
                            >
                              VALVE
                            </Badge>
                          </div>
                          <p
                            className={cn(
                              "text-[10px] leading-tight truncate-2-lines",
                              activeSearch?.query === valve.name
                                ? "text-white/80"
                                : "text-muted-foreground",
                            )}
                          >
                            {valve.notes}
                          </p>
                        </button>
                      ))
                    ) : (
                      <div className="flex flex-col items-center justify-center p-8 text-center gap-2 opacity-50">
                        <Search className="h-8 w-8" />
                        <p className="text-xs font-bold">{t("common.noResults")}</p>
                      </div>
                    )}
                  </div>
                </ScrollArea>
              </motion.div>
            )}
          </AnimatePresence>

          {/* Floating Sidebar Toggle (Desktop/Closed) */}
          {activeDoc === "pfd" && !isSidebarOpen && (
            <Button
              variant="default"
              size="icon"
              className="hidden xl:flex absolute right-4 top-4 h-10 w-10 rounded-xl shadow-xl z-30 bg-white dark:bg-slate-900 text-primary border border-primary/20"
              onClick={() => setIsSidebarOpen(true)}
            >
              <PanelLeftOpen className="h-5 w-5" />
            </Button>
          )}

          {/* Diagram PDF Viewer Area */}
          <div className="flex-1 h-full relative overflow-hidden">
            <div className="absolute inset-0 z-0">
              {mounted ? (
                <Suspense
                  fallback={
                    <div className="flex flex-col items-center justify-center h-full gap-4">
                      <Loader2 className="h-10 w-10 animate-spin text-primary" />
                      <p className="text-xs font-black text-muted-foreground tracking-widest uppercase animate-pulse">
                        {t("diagram.loading")}
                      </p>
                    </div>
                  }
                >
                  <PdfViewer
                    key={activeDoc}
                    ref={pdfRef}
                    url={currentUrl}
                    jumpToPage={activeDoc === "pfd" ? targetPage : 1}
                    initialSearch={activeDoc === "pfd" ? activeSearch : null}
                    isSearchOpenExternally={activeDoc === "pfd" && isPdfSearchOpen}
                    onSearchClose={() => setIsPdfSearchOpen(false)}
                    enableIndex={activeDoc === "pfd"}
                    preserveColors={activeDoc === "pumping"}
                  />
                </Suspense>
              ) : (
                <div className="flex flex-col items-center justify-center h-full gap-4">
                  <Loader2 className="h-10 w-10 animate-spin text-primary" />
                </div>
              )}
            </div>

            {/* Overlaid UI components for Viewer */}
            <div className="absolute inset-0 pointer-events-none z-20 flex flex-col p-4 sm:p-6 justify-between">
              <div className="flex-1" />

              <div className="flex items-end justify-between gap-4 pointer-events-none">
                <div className="flex-1 flex justify-start">
                  <AnimatePresence>
                    {activeDoc === "pfd" && activeSearch && (
                      <motion.div
                        initial={{ opacity: 0, y: 20 }}
                        animate={{ opacity: 1, y: 0 }}
                        exit={{ opacity: 0, y: 20 }}
                        className="bg-primary/95 backdrop-blur-xl text-white p-3 px-5 rounded-2xl shadow-2xl border border-white/20 pointer-events-auto flex items-center gap-4 cursor-pointer"
                        onClick={() => setActiveSearch(null)}
                      >
                        <div className="h-8 w-8 rounded-full bg-white/20 flex items-center justify-center animate-pulse">
                          <Target className="h-4 w-4" />
                        </div>
                        <div className="flex flex-col">
                          <span className="text-[9px] font-black opacity-70 uppercase tracking-widest">
                            Active Target
                          </span>
                          <span className="text-xs font-bold">{activeSearch.query}</span>
                        </div>
                        <X className="h-4 w-4 ml-2 opacity-50 hover:opacity-100" />
                      </motion.div>
                    )}
                  </AnimatePresence>
                </div>

                {/* Floating Controls */}
                <div className="flex flex-col items-center gap-3 pointer-events-auto">
                  <div className="flex flex-col items-center gap-2 bg-white/80 dark:bg-slate-900/80 backdrop-blur-xl border border-border/50 p-2 rounded-2xl shadow-2xl">
                    {activeDoc === "pfd" && (
                      <>
                        <Button
                          variant="default"
                          size="icon"
                          className="h-9 w-9 rounded-xl bg-primary text-white shadow-lg hover:scale-105 transition-transform"
                          onClick={() => {
                            setIsPdfSearchOpen(true);
                            hapticFeedback("light");
                          }}
                          title={t("diagram.search")}
                        >
                          <Search className="h-4 w-4" />
                        </Button>
                        <div className="w-6 h-px bg-border/50" />
                      </>
                    )}

                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 rounded-lg hover:bg-primary/10 transition-colors"
                      onClick={() => {
                        hapticFeedback("light");
                        pdfRef.current?.zoomIn();
                      }}
                    >
                      <Plus className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 rounded-lg hover:bg-primary/10 transition-colors"
                      onClick={() => {
                        hapticFeedback("light");
                        pdfRef.current?.zoomOut();
                      }}
                    >
                      <Minus className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 rounded-lg hover:bg-primary/10 transition-colors"
                      onClick={() => {
                        hapticFeedback("light");
                        pdfRef.current?.resetTransform();
                      }}
                    >
                      <RotateCcw className="h-4 w-4" />
                    </Button>

                    <div className="w-6 h-px bg-border/50" />

                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 rounded-lg hover:bg-primary/10 transition-colors"
                      onClick={() => {
                        hapticFeedback("medium");
                        setIsWide(!isWide);
                      }}
                      title={isWide ? t("diagram.closeWide") : t("diagram.wideView")}
                    >
                      {isWide ? <X className="h-4 w-4" /> : <Maximize2 className="h-4 w-4" />}
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 rounded-lg hover:bg-primary/10 transition-colors"
                      onClick={() => {
                        hapticFeedback("light");
                        downloadUrl(currentUrl, DOC_FILENAMES[activeDoc]);
                      }}
                      title={t("diagram.downloadPdf")}
                    >
                      <Download className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
    </motion.div>
  );
}
