import { useState, useEffect, useRef, useMemo } from "react";
import { useTranslation } from "react-i18next";
import { Document, Page, pdfjs } from "react-pdf";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { ScrollArea } from "@/components/ui/scroll-area";
import {
  ChevronLeft,
  ChevronRight,
  Download,
  Loader2,
  ZoomIn,
  ZoomOut,
  RotateCcw,
  BookOpen,
  Maximize2,
  X,
} from "lucide-react";
import { downloadUrl } from "@/lib/native-save";
import { hapticFeedback } from "@/lib/haptics";
import { cn } from "@/lib/utils";
import "react-pdf/dist/Page/AnnotationLayer.css";
import "react-pdf/dist/Page/TextLayer.css";

pdfjs.GlobalWorkerOptions.workerSrc = `//unpkg.com/pdfjs-dist@${pdfjs.version}/build/pdf.worker.min.mjs`;

const MAX_CANVAS_SIDE = 4096;
const MAX_CANVAS_AREA = 15_000_000;

function computeSafeDpr(
  displayWidth: number,
  displayHeight: number,
  desiredDpr: number,
): number {
  const safeW = Math.max(1, displayWidth);
  const safeH = Math.max(1, displayHeight);
  const maxBySide = MAX_CANVAS_SIDE / Math.max(safeW, safeH);
  const maxByArea = Math.sqrt(MAX_CANVAS_AREA / (safeW * safeH));
  const clampedMax = Math.max(0.5, Math.min(maxBySide, maxByArea));
  return Math.max(0.5, Math.min(desiredDpr, clampedMax));
}

const CHAPTERS = [
  { page: 1, titleAr: "الغلاف", titleEn: "Cover" },
  { page: 2, titleAr: "فهرس المحتويات", titleEn: "Table of Contents" },
  { page: 3, titleAr: "الفصل 1: نبذة عامة عن المحطة", titleEn: "Ch 1: Station Overview" },
  { page: 4, titleAr: "الفصل 2: خطوط الأنابيب", titleEn: "Ch 2: Pipelines" },
  { page: 6, titleAr: "الفصل 3: الخزانات ذات السقف العائم", titleEn: "Ch 3: Floating Roof Tanks" },
  { page: 12, titleAr: "الفصل 4: المضخات المساعدة (Booster)", titleEn: "Ch 4: Booster Pumps" },
  { page: 17, titleAr: "الفصل 5: التوربينات الغازية", titleEn: "Ch 5: Gas Turbines" },
  { page: 21, titleAr: "الفصل 6: الصمامات والمنظومات المساندة", titleEn: "Ch 6: Valves & Support Systems" },
  { page: 22, titleAr: "الفصل 7: المخططات", titleEn: "Ch 7: Diagrams" },
  { page: 28, titleAr: "الفصل 8: عمليات التشغيل", titleEn: "Ch 8: Process Operations" },
  { page: 32, titleAr: "الفصل 9: القراءات والحسابات", titleEn: "Ch 9: Readings & Calculations" },
  { page: 34, titleAr: "الفصل 10: واجبات الموظفين", titleEn: "Ch 10: Staff Duties" },
  { page: 37, titleAr: "الفصل 11: السلامة والطوارئ", titleEn: "Ch 11: Safety & Emergency" },
  { page: 38, titleAr: "الملحقات (المختصرات، الصمامات، المصطلحات)", titleEn: "Appendices" },
];

interface Props {
  url: string;
  isWide: boolean;
  onToggleWide: () => void;
}

export default function TechnicalGuideViewer({ url, isWide, onToggleWide }: Props) {
  const { t, i18n } = useTranslation();
  const isRtl = i18n.language === "ar";
  const [numPages, setNumPages] = useState(0);
  const [pageNumber, setPageNumber] = useState(1);
  const [pageInput, setPageInput] = useState("1");
  const [scale, setScale] = useState(1);
  const [containerWidth, setContainerWidth] = useState(720);
  const [pageAspect, setPageAspect] = useState(1.414); // default A4 height/width
  const [isTocOpen, setIsTocOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setPageInput(String(pageNumber));
  }, [pageNumber]);

  useEffect(() => {
    const updateWidth = () => {
      if (containerRef.current) {
        const w = containerRef.current.clientWidth - 24;
        setContainerWidth(Math.max(260, Math.min(w, 820)));
      }
    };
    updateWidth();
    window.addEventListener("resize", updateWidth);
    return () => window.removeEventListener("resize", updateWidth);
  }, [isWide]);

  const renderedWidth = Math.round(containerWidth * scale);
  const renderedHeight = Math.round(renderedWidth * pageAspect);

  const safeDpr = useMemo(() => {
    const nativeDpr = window.devicePixelRatio || 1;
    // Always supersample at least 2x so fine Arabic text, tables, and embedded diagrams stay razor sharp
    const desired = Math.max(2, Math.min(3, nativeDpr * (scale >= 1.5 ? 1.25 : 1.5)));
    return computeSafeDpr(renderedWidth, renderedHeight, desired);
  }, [renderedWidth, renderedHeight, scale]);

  const goToPage = (p: number) => {
    if (!numPages) return;
    const clamped = Math.max(1, Math.min(numPages, p));
    setPageNumber(clamped);
    hapticFeedback("light");
    containerRef.current?.scrollTo({ top: 0, behavior: "smooth" });
  };

  const commitPageInput = () => {
    const parsed = parseInt(pageInput, 10);
    if (!Number.isNaN(parsed)) {
      goToPage(parsed);
    } else {
      setPageInput(String(pageNumber));
    }
  };

  return (
    <div className="flex flex-col w-full h-full bg-slate-100 dark:bg-slate-900/70">
      {/* Compact Single-Row Toolbar */}
      <div className="flex items-center justify-between gap-2 border-b bg-background/95 backdrop-blur px-2.5 sm:px-4 py-2 shrink-0">
        <div className="flex items-center gap-1.5 min-w-0">
          {/* Chapters / TOC Popover */}
          <Popover open={isTocOpen} onOpenChange={setIsTocOpen}>
            <PopoverTrigger asChild>
              <Button
                variant="outline"
                size="sm"
                className="h-8 gap-1.5 px-2.5 text-xs font-bold shrink-0"
                title={t("diagram.chapters")}
              >
                <BookOpen className="h-3.5 w-3.5 text-primary" />
                <span className="hidden sm:inline">{t("diagram.chapters")}</span>
              </Button>
            </PopoverTrigger>
            <PopoverContent className="w-72 p-2" align="start">
              <div className="px-2 pb-2 mb-1 border-b text-xs font-black text-foreground">
                {t("diagram.tabGuide")} — {t("diagram.chapters")}
              </div>
              <ScrollArea className="h-72">
                <div className="space-y-0.5 pr-1">
                  {CHAPTERS.map((ch) => (
                    <button
                      key={ch.page}
                      type="button"
                      onClick={() => {
                        goToPage(ch.page);
                        setIsTocOpen(false);
                      }}
                      className={cn(
                        "w-full flex items-center justify-between gap-2 rounded-lg px-2.5 py-2 text-start text-xs transition-colors",
                        pageNumber === ch.page
                          ? "bg-primary text-primary-foreground font-bold"
                          : "hover:bg-muted text-foreground",
                      )}
                    >
                      <span className="truncate">{isRtl ? ch.titleAr : ch.titleEn}</span>
                      <span
                        className={cn(
                          "text-[10px] font-mono shrink-0",
                          pageNumber === ch.page ? "text-primary-foreground/80" : "text-muted-foreground",
                        )}
                      >
                        {ch.page}
                      </span>
                    </button>
                  ))}
                </div>
              </ScrollArea>
            </PopoverContent>
          </Popover>

          {/* Pagination */}
          <div className="flex items-center gap-1 rounded-lg border bg-card px-1 h-8 shrink-0">
            <Button
              variant="ghost"
              size="icon"
              className="h-6 w-6"
              disabled={pageNumber <= 1}
              onClick={() => goToPage(pageNumber - 1)}
              aria-label="Previous page"
            >
              {isRtl ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
            </Button>
            <div className="flex items-center gap-1 text-xs font-mono">
              <Input
                value={pageInput}
                onChange={(e) => setPageInput(e.target.value)}
                onBlur={commitPageInput}
                onKeyDown={(e) => e.key === "Enter" && commitPageInput()}
                className="h-6 w-10 px-1 text-center text-xs font-mono border-0 bg-muted/60 focus-visible:ring-1"
                inputMode="numeric"
              />
              <span className="text-muted-foreground px-0.5">/ {numPages || "—"}</span>
            </div>
            <Button
              variant="ghost"
              size="icon"
              className="h-6 w-6"
              disabled={!numPages || pageNumber >= numPages}
              onClick={() => goToPage(pageNumber + 1)}
              aria-label="Next page"
            >
              {isRtl ? <ChevronLeft className="h-4 w-4" /> : <ChevronRight className="h-4 w-4" />}
            </Button>
          </div>
        </div>

        {/* Zoom + Fullscreen + Download */}
        <div className="flex items-center gap-1 shrink-0">
          <Button
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            onClick={() => setScale((s) => Math.max(0.5, +(s - 0.25).toFixed(2)))}
            title="Zoom out"
          >
            <ZoomOut className="h-4 w-4" />
          </Button>
          <span className="text-[11px] font-mono text-muted-foreground w-10 text-center hidden sm:inline">
            {Math.round(scale * 100)}%
          </span>
          <Button
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            onClick={() => setScale((s) => Math.min(3.25, +(s + 0.25).toFixed(2)))}
            title="Zoom in"
          >
            <ZoomIn className="h-4 w-4" />
          </Button>
          <Button
            variant="ghost"
            size="icon"
            className="h-8 w-8 hidden sm:inline-flex"
            onClick={() => setScale(1)}
            title="Reset zoom"
          >
            <RotateCcw className="h-3.5 w-3.5" />
          </Button>
          <Button
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            onClick={() => {
              hapticFeedback("medium");
              onToggleWide();
            }}
            title={isWide ? t("diagram.closeWide") : t("diagram.wideView")}
          >
            {isWide ? <X className="h-4 w-4" /> : <Maximize2 className="h-4 w-4" />}
          </Button>
          <Button
            variant="ghost"
            size="icon"
            className="h-8 w-8"
            onClick={() => {
              hapticFeedback("light");
              downloadUrl(url, "PS1-Technical-Guide.pdf");
            }}
            title={t("diagram.downloadPdf")}
          >
            <Download className="h-4 w-4" />
          </Button>
        </div>
      </div>

      {/* Block scroll container (avoids flexbox left/right edge clipping when zoomed!) */}
      <div
        ref={containerRef}
        dir="ltr"
        className="flex-1 overflow-auto p-3 sm:p-5"
      >
        <Document
          file={url}
          onLoadSuccess={(doc) => {
            setNumPages(doc.numPages);
            setPageNumber((prev) => Math.min(prev, doc.numPages));
          }}
          loading={
            <div className="flex flex-col items-center justify-center py-24 gap-3">
              <Loader2 className="h-8 w-8 animate-spin text-primary" />
              <span className="text-xs font-bold text-muted-foreground">{t("diagram.loading")}</span>
            </div>
          }
          error={
            <div className="p-12 text-center text-destructive font-bold">
              {t("diagram.pdfErrorTitle")}
            </div>
          }
        >
          <div className="mx-auto w-fit bg-white shadow-xl border border-border/60 rounded-lg overflow-hidden">
            <Page
              pageNumber={pageNumber}
              width={renderedWidth}
              devicePixelRatio={safeDpr}
              canvasBackground="#ffffff"
              renderTextLayer={false}
              renderAnnotationLayer={false}
              onLoadSuccess={(page) => {
                const vp = page.getViewport({ scale: 1 });
                if (vp.width > 0 && vp.height > 0) setPageAspect(vp.height / vp.width);
              }}
              loading={
                <div className="flex items-center justify-center py-32 px-16">
                  <Loader2 className="h-7 w-7 animate-spin text-primary" />
                </div>
              }
              className="guide-page-sharp"
            />
          </div>
        </Document>
      </div>

      <style dangerouslySetInnerHTML={{ __html: `
        .guide-page-sharp canvas { display: block; max-width: none; }
      `}} />
    </div>
  );
}
