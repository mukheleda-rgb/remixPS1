import React, {
  useState, useEffect, useRef, useCallback,
  useImperativeHandle, forwardRef,
} from "react";
import { useTranslation } from "react-i18next";
import { Document, Page, pdfjs } from "react-pdf";
import { motion, AnimatePresence } from "motion/react";
import { 
  Search, ChevronLeft, ChevronRight, X, Loader2
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { TransformWrapper, TransformComponent } from "react-zoom-pan-pinch";
import { hapticFeedback } from "@/lib/haptics";
import "react-pdf/dist/Page/AnnotationLayer.css";
import "react-pdf/dist/Page/TextLayer.css";

pdfjs.GlobalWorkerOptions.workerSrc = `//unpkg.com/pdfjs-dist@${pdfjs.version}/build/pdf.worker.min.mjs`;

// ─── فهرس النصوص المُستخرج مسبقاً من Python ─────────────────────────────────
// [page, x, y, w, h, pageW, pageH, text]  — x,y من أعلى يسار الصفحة
type IndexEntry = [number,number,number,number,number,number,number,string];
const PDF_INDEX: IndexEntry[] = [[1,76.5,65.9,76.7,12.0,1907.3,1646.6,"Outer pipelines"],[1,41.6,93.9,23.0,12.0,1907.3,1646.6,"PIPE"],[1,102.0,93.9,46.8,12.0,1907.3,1646.6,"Diameter"],[1,170.2,93.9,54.9,12.0,1907.3,1646.6,"Length KM"],[1,248.4,86.7,43.1,26.4,1907.3,1646.6,"Design Design Capacity Capacity"],[1,310.9,93.9,62.9,12.0,1907.3,1646.6,"construction"],[1,29.9,118.6,49.4,58.3,1907.3,1646.6,"Strategic Strategic pipeline pipeline Flexibility Flexibility pipeline pipeline"],[1,116.5,125.8,17.8,12.0,1907.3,1646.6,"42\""],[1,116.5,157.7,17.8,12.0,1907.3,1646.6,"36\""],[1,19.0,189.6,68.3,12.0,1907.3,1646.6,"Tuba pipeline"],[1,116.5,189.6,17.8,12.0,1907.3,1646.6,"42\""],[1,36.5,221.5,33.4,12.0,1907.3,1646.6,"Artawy"],[1,36.4,253.5,33.5,12.0,1907.3,1646.6,"Luhais"],[1,32.6,285.4,44.0,12.0,1907.3,1646.6,"Pro 517"],[1,37.4,317.3,31.6,12.0,1907.3,1646.6,"MUSH"],[1,43.0,349.2,20.3,12.0,1907.3,1646.6,"Ds1"],[1,43.0,381.1,20.3,12.0,1907.3,1646.6,"Ds2"],[1,43.0,411.7,20.3,12.0,1907.3,1646.6,"Ds3"],[1,43.0,436.9,20.3,12.0,1907.3,1646.6,"Ds4"],[1,42.3,462.0,21.6,12.0,1907.3,1646.6,"DS5"],[1,29.3,480.3,47.6,34.0,1907.3,1646.6,"Reverse Reverse flexibility flexibility ( ZU2- PS1) ( ZU2- PS1)"],[1,40.1,520.7,26.1,12.0,1907.3,1646.6,"Suba"],[1,31.8,548.6,45.1,10.0,1907.3,1646.6,"WQ1 new"],[1,34.0,572.5,38.2,10.0,1907.3,1646.6,"WQ1 old"],[1,116.5,221.5,17.8,12.0,1907.3,1646.6,"24\""],[1,116.5,253.5,17.8,12.0,1907.3,1646.6,"16\""],[1,116.5,285.4,17.8,12.0,1907.3,1646.6,"16\""],[1,116.5,317.3,17.8,12.0,1907.3,1646.6,"24\""],[1,116.5,349.2,17.8,12.0,1907.3,1646.6,"28\""],[1,116.5,381.1,17.8,12.0,1907.3,1646.6,"24\""],[1,116.5,411.7,17.8,12.0,1907.3,1646.6,"20\""],[1,116.5,436.9,17.8,12.0,1907.3,1646.6,"28\""],[1,116.5,462.0,17.8,12.0,1907.3,1646.6,"20\""],[1,116.5,491.3,17.8,12.0,1907.3,1646.6,"42\""],[1,116.5,520.7,17.8,12.0,1907.3,1646.6,"16\""],[1,116.5,547.5,17.8,12.0,1907.3,1646.6,"32\""],[1,116.5,570.8,17.8,12.0,1907.3,1646.6,"28\""],[1,187.2,125.8,21.1,12.0,1907.3,1646.6,"668"],[1,242.3,125.8,55.3,12.0,1907.3,1646.6,"1,100,000"],[1,328.2,125.8,28.1,12.0,1907.3,1646.6,"2012"],[1,190.7,157.7,14.1,12.0,1907.3,1646.6,"37"],[1,190.7,189.6,14.1,12.0,1907.3,1646.6,"24"],[1,190.7,221.5,14.1,12.0,1907.3,1646.6,"30"],[1,190.7,253.5,14.1,12.0,1907.3,1646.6,"58"],[1,190.7,285.4,14.1,12.0,1907.3,1646.6,"24"],[1,190.7,317.3,14.1,12.0,1907.3,1646.6,"30"],[1,194.2,349.2,7.0,12.0,1907.3,1646.6,"2"],[1,194.2,381.1,7.0,12.0,1907.3,1646.6,"9"],[1,194.2,411.7,7.0,12.0,1907.3,1646.6,"5"],[1,189.2,436.9,17.1,12.0,1907.3,1646.6,"7,5"],[1,190.7,462.0,14.1,12.0,1907.3,1646.6,"14"],[1,190.7,491.3,14.1,12.0,1907.3,1646.6,"40"],[1,196.2,520.7,3.0,12.0,1907.3,1646.6,"-"],[1,196.2,546.9,3.0,12.0,1907.3,1646.6,"-"],[1,242.3,157.7,55.2,12.0,1907.3,1646.6,"1,000,000"],[1,328.2,157.7,28.1,12.0,1907.3,1646.6,"1982"],[1,242.3,189.6,55.2,12.0,1907.3,1646.6,"1,200,000"],[1,328.2,189.6,28.1,12.0,1907.3,1646.6,"1985"],[1,248.9,221.5,42.2,12.0,1907.3,1646.6,"408000"],[1,328.2,221.5,28.1,12.0,1907.3,1646.6,"2026"],[1,268.5,253.5,3.0,12.0,1907.3,1646.6,"-"],[1,268.5,285.4,3.0,12.0,1907.3,1646.6,"-"],[1,328.2,253.5,28.1,12.0,1907.3,1646.6,"2017"],[1,328.2,285.4,28.1,12.0,1907.3,1646.6,"1986"],[1,248.9,317.3,42.2,12.0,1907.3,1646.6,"408000"],[1,340.8,317.3,3.0,12.0,1907.3,1646.6,"-"],[1,252.4,349.2,35.2,12.0,1907.3,1646.6,"36000"],[1,328.2,349.2,28.1,12.0,1907.3,1646.6,"1972"],[1,248.9,381.1,42.2,12.0,1907.3,1646.6,"408000"],[1,328.2,381.1,28.1,12.0,1907.3,1646.6,"1972"],[1,248.9,411.7,42.2,12.0,1907.3,1646.6,"264000"],[1,248.9,436.9,42.2,12.0,1907.3,1646.6,"408000"],[1,248.9,462.0,42.2,12.0,1907.3,1646.6,"264000"],[1,328.2,411.7,28.1,12.0,1907.3,1646.6,"1972"],[1,328.2,436.9,28.1,12.0,1907.3,1646.6,"1972"],[1,328.2,462.0,28.1,12.0,1907.3,1646.6,"1972"],[1,268.5,491.3,3.0,12.0,1907.3,1646.6,"-"],[1,268.5,520.7,3.0,12.0,1907.3,1646.6,"-"],[1,268.5,546.9,3.0,12.0,1907.3,1646.6,"-"],[1,310.9,484.1,62.9,26.4,1907.3,1646.6,"Under Under construction construction"],[1,340.8,520.7,3.0,12.0,1907.3,1646.6,"-"],[1,340.8,546.9,3.0,12.0,1907.3,1646.6,"-"],[1,360.3,610.9,45.4,12.0,1907.3,1646.6,"20\" DS5"],[1,367.6,640.7,45.4,12.0,1907.3,1646.6,"28\" DS4"],[1,364.6,673.0,45.4,12.0,1907.3,1646.6,"20\" DS3"],[1,617.7,623.9,15.9,8.0,1907.3,1646.6,"M12"],[1,669.0,599.1,17.6,10.0,1907.3,1646.6,"140"],[1,671.3,668.0,11.7,10.0,1907.3,1646.6,"68"],[1,175.4,729.4,162.2,29.0,1907.3,1646.6,"13\" From MSHARF SAUTH No2 12\" From MSHARF SAUTH No1"],[1,318.3,905.7,48.5,12.0,1907.3,1646.6,"28\" DS1"],[1,569.1,805.8,17.6,10.0,1907.3,1646.6,"201"],[1,610.7,845.8,19.7,10.0,1907.3,1646.6,"M11"],[1,638.9,895.5,11.7,10.0,1907.3,1646.6,"20"],[1,548.1,927.4,10.0,14.9,1907.3,1646.6,"\" 8 2"],[1,548.8,973.8,10.0,14.9,1907.3,1646.6,"\" 0 3"],[1,546.4,1052.1,10.0,14.9,1907.3,1646.6,"\" 2 4"],[1,586.1,1009.2,17.6,10.0,1907.3,1646.6,"203"],[1,764.3,958.5,17.6,10.0,1907.3,1646.6,"141"],[1,692.9,932.7,11.7,10.0,1907.3,1646.6,"19"],[1,723.0,954.2,12.0,10.9,1907.3,1646.6,"8 \""],[1,723.0,968.0,12.0,72.2,1907.3,1646.6,"G A S f r o m N G L"],[1,1504.0,126.5,53.8,26.4,1907.3,1646.6,"Tankers Unloading"],[1,1522.8,160.7,13.2,12.0,1907.3,1646.6,"Pit"],[1,1662.4,141.8,88.1,80.1,1907.3,1646.6,"PS 1 AREA 36 دمحا دلخم"],[1,1721.0,207.8,12.1,14.0,1907.3,1646.6,"م ."],[1,1344.0,421.1,14.9,10.0,1907.3,1646.6,"24\""],[1,1323.5,443.6,14.9,10.0,1907.3,1646.6,"32\""],[1,1528.7,420.0,16.7,10.0,1907.3,1646.6,"PCV"],[1,1777.2,347.0,95.5,12.0,1907.3,1646.6,"By PASS dead pipe"],[1,1847.8,505.0,12.0,41.1,1907.3,1646.6,"w e n Q W"],[1,1847.8,549.1,12.0,17.8,1907.3,1646.6,"\" 2 3"],[1,988.6,188.0,33.2,9.0,1907.3,1646.6,"H.V MOV"],[1,1009.8,207.2,11.9,6.0,1907.3,1646.6,"MOV"],[1,1010.7,237.1,11.9,6.0,1907.3,1646.6,"MOV"],[1,886.5,247.0,40.3,10.0,1907.3,1646.6,"H.V PCV"],[1,939.0,246.8,12.9,9.0,1907.3,1646.6,"H.V"],[1,886.5,274.6,12.9,9.0,1907.3,1646.6,"H.V"],[1,937.6,274.6,12.9,9.0,1907.3,1646.6,"H.V"],[1,886.5,297.8,12.9,9.0,1907.3,1646.6,"H.V"],[1,908.7,297.0,16.7,10.0,1907.3,1646.6,"PCV"],[1,939.0,298.6,12.9,9.0,1907.3,1646.6,"H.V"],[1,740.7,305.5,88.8,12.0,1907.3,1646.6,"From ARTAWI 24\""],[1,945.5,440.5,51.7,12.0,1907.3,1646.6,"16\" SUBA"],[1,1029.3,491.0,69.2,12.0,1907.3,1646.6,"24\" DS2 new"],[1,891.7,553.2,14.9,10.0,1907.3,1646.6,"28\""],[1,985.9,648.0,14.0,10.0,1907.3,1646.6,"M8"],[1,1160.3,673.3,11.7,10.0,1907.3,1646.6,"52"],[1,1185.8,673.3,11.7,10.0,1907.3,1646.6,"53"],[1,814.0,716.3,12.6,9.0,1907.3,1646.6,"M5"],[1,871.7,762.4,14.0,10.0,1907.3,1646.6,"M6"],[1,929.5,853.9,14.0,10.0,1907.3,1646.6,"M9"],[1,919.9,899.0,19.7,10.0,1907.3,1646.6,"M10"],[1,1038.1,863.9,94.8,10.0,1907.3,1646.6,"28\" Receive Header 2"],[1,1054.3,908.7,97.2,10.0,1907.3,1646.6,"36\" Receive Header 1"],[1,1206.2,767.9,10.0,74.0,1907.3,1646.6,"3 2 \" R E L E F E P P E"],[1,1206.2,807.2,10.0,2.5,1907.3,1646.6,"I"],[1,1206.2,828.4,10.0,2.5,1907.3,1646.6,"I"],[1,1260.5,415.1,13.4,9.0,1907.3,1646.6,"32\""],[1,1260.8,446.9,13.4,9.0,1907.3,1646.6,"24\""],[1,1256.3,476.7,14.9,10.0,1907.3,1646.6,"42\""],[1,1256.6,651.4,11.7,10.0,1907.3,1646.6,"54"],[1,1257.4,700.2,21.1,12.0,1907.3,1646.6,"300"],[1,1239.6,828.0,12.0,40.9,1907.3,1646.6,"4 2 \" S T R"],[1,1475.7,704.2,108.6,12.0,1907.3,1646.6,"42\" ALTRNATIVE STR"],[1,1448.0,805.2,109.7,14.0,1907.3,1646.6,"42\" 2ND STR  Dead"],[1,1538.5,1037.2,66.9,26.4,1907.3,1646.6,"TUBA SLOPE TANK 30 m3"],[1,1559.8,1109.4,15.8,9.0,1907.3,1646.6,"202"],[1,1562.3,1199.8,17.6,10.0,1907.3,1646.6,"205"],[1,1592.2,1150.0,15.8,9.0,1907.3,1646.6,"204"],[1,51.4,1091.7,89.0,12.0,1907.3,1646.6,"8\" GAS from NGL"],[1,397.2,1103.9,90.8,12.0,1907.3,1646.6,"42\" 1ST STR  dead"],[1,1206.0,1099.5,14.1,8.0,1907.3,1646.6,"103"],[1,1307.5,1099.6,17.6,10.0,1907.3,1646.6,"104"],[1,1355.8,1097.6,17.6,10.0,1907.3,1646.6,"105"],[1,183.1,1172.9,17.6,10.0,1907.3,1646.6,"110"],[1,256.9,1180.0,74.9,17.6,1907.3,1646.6,"CHEMICAL INJECTION UNIT dead"],[1,61.9,1441.4,12.0,36.9,1907.3,1646.6,"1 S P O T"],[1,81.9,1457.2,92.0,12.0,1907.3,1646.6,"TO PS2 Dead Pipe"],[1,226.7,1470.4,16.7,10.0,1907.3,1646.6,"305"],[1,219.7,1533.7,15.0,9.0,1907.3,1646.6,"302"],[1,187.1,1563.3,15.0,9.0,1907.3,1646.6,"303"],[1,81.6,1589.7,60.7,12.0,1907.3,1646.6,"FROM SABA"],[1,133.3,1604.5,59.5,12.0,1907.3,1646.6,"42\" To PS2"],[1,526.9,1411.5,67.0,12.0,1907.3,1646.6,"42\" BY PASS"],[1,528.7,1444.3,114.6,12.0,1907.3,1646.6,"42\" 2ND STR dead pipe"],[1,723.7,1575.9,70.2,26.4,1907.3,1646.6,"DS2 Old dead pipe"],[1,838.3,1508.3,12.0,3.0,1907.3,1646.6,"I"],[1,838.3,1451.9,12.0,139.4,1907.3,1646.6,"F r o m L U H A S o d D e a d p p e"],[1,838.3,1527.3,12.0,2.8,1907.3,1646.6,"l"],[1,838.3,1575.8,12.0,2.8,1907.3,1646.6,"i"],[1,1178.5,1223.0,66.4,10.0,1907.3,1646.6,"30\" FLEXIBLITY"],[1,1501.7,1220.0,5.8,10.0,1907.3,1646.6,"8"],[1,1107.2,1333.5,50.6,12.0,1907.3,1646.6,"42\" TUBA"],[1,1530.3,1396.7,17.6,10.0,1907.3,1646.6,"517"],[1,1485.9,1414.7,14.1,8.0,1907.3,1646.6,"109"],[1,1612.4,1411.9,15.8,9.0,1907.3,1646.6,"206"],[1,1768.7,1404.7,17.6,10.0,1907.3,1646.6,"301"],[1,1283.6,1497.7,15.8,9.0,1907.3,1646.6,"307"],[1,1337.3,1486.6,63.9,14.0,1907.3,1646.6,"METERING"],[1,1449.2,1497.7,15.8,9.0,1907.3,1646.6,"306"],[1,1296.6,1586.0,60.1,19.8,1907.3,1646.6,"CHEMICAL INJECTION UNIT"],[1,1517.8,1478.3,10.0,98.9,1907.3,1646.6,"3 6 \" Z 1 \ Z 2 ( F L E X B L I T Y )"],[1,1517.8,1548.5,10.0,2.5,1907.3,1646.6,"I"],[1,1551.9,1480.0,12.0,90.5,1907.3,1646.6,"2 4 \" P R O J E C T 5 1 7"],[1,1589.0,1497.8,12.0,18.8,1907.3,1646.6,"4 2 \""],[1,1589.0,1519.7,12.0,26.8,1907.3,1646.6,"T U B A"],[1,1627.3,1492.0,12.0,17.8,1907.3,1646.6,"2 8 \""],[1,1627.3,1512.9,12.0,42.9,1907.3,1646.6,"W Q 1 o d"],[1,1627.3,1546.6,12.0,2.8,1907.3,1646.6,"l"],[1,892.2,1415.5,12.0,173.6,1907.3,1646.6,"F r o m H A M M A R M S H R F d e a d p p e"],[1,892.2,1526.6,12.0,3.0,1907.3,1646.6,"I"],[1,892.2,1573.7,12.0,2.8,1907.3,1646.6,"i"],[1,873.2,1463.9,12.0,87.1,1907.3,1646.6,"1 6 \" F r o m L U H A S"],[1,873.2,1541.1,12.0,3.0,1907.3,1646.6,"I"],[2,560.5,145.5,120.7,39.6,2383.6,1683.7,"POWER Generator Unite"],[2,208.3,396.1,63.9,30.8,2383.6,1683.7,"GAS METERING"],[2,172.5,432.9,12.0,129.7,2383.6,1683.7,"e t i n U r o t a r e n e G r e w o P o T"],[2,172.5,565.5,12.0,10.9,2383.6,1683.7,"\" 6"],[2,285.6,546.7,105.2,12.0,2383.6,1683.7,"8\" To Turbines Unite"],[2,479.3,367.2,36.4,30.0,2383.6,1683.7,"K1"],[2,793.9,367.2,36.4,30.0,2383.6,1683.7,"K2"],[2,486.3,487.6,11.7,10.0,2383.6,1683.7,"79"],[2,524.8,488.6,5.8,10.0,2383.6,1683.7,"6"],[2,650.8,491.6,14.9,10.0,2383.6,1683.7,"36\""],[2,792.1,487.5,5.8,10.0,2383.6,1683.7,"7"],[2,824.6,488.0,11.7,10.0,2383.6,1683.7,"80"],[2,540.5,584.9,14.9,10.0,2383.6,1683.7,"36\""],[2,629.5,583.2,5.8,10.0,2383.6,1683.7,"5"],[2,600.7,602.0,11.9,8.0,2383.6,1683.7,"32\""],[2,706.9,585.7,14.9,10.0,2383.6,1683.7,"42\""],[2,745.5,598.8,5.8,10.0,2383.6,1683.7,"8"],[2,425.0,644.1,11.7,10.0,2383.6,1683.7,"71"],[2,463.6,648.4,11.7,10.0,2383.6,1683.7,"70"],[2,412.0,683.6,11.7,10.0,2383.6,1683.7,"72"],[2,410.9,706.8,11.7,10.0,2383.6,1683.7,"73"],[2,630.4,658.1,14.9,10.0,2383.6,1683.7,"30\""],[2,553.9,677.0,14.9,10.0,2383.6,1683.7,"32\""],[2,755.3,653.8,11.7,10.0,2383.6,1683.7,"15"],[2,755.3,675.0,11.7,10.0,2383.6,1683.7,"14"],[2,798.2,672.4,11.7,10.0,2383.6,1683.7,"96"],[2,818.9,715.2,17.5,10.0,2383.6,1683.7,"BP1"],[2,621.9,808.5,14.9,10.0,2383.6,1683.7,"30\""],[2,626.4,845.6,5.8,10.0,2383.6,1683.7,"9"],[2,655.9,834.0,14.9,10.0,2383.6,1683.7,"32\""],[2,757.0,806.1,11.7,10.0,2383.6,1683.7,"17"],[2,758.8,840.2,11.7,10.0,2383.6,1683.7,"18"],[2,706.9,849.1,14.9,10.0,2383.6,1683.7,"42\""],[2,732.9,845.4,11.7,10.0,2383.6,1683.7,"12"],[2,542.3,849.2,14.9,10.0,2383.6,1683.7,"36\""],[2,512.2,904.9,11.7,10.0,2383.6,1683.7,"10"],[2,642.3,896.4,14.9,10.0,2383.6,1683.7,"36\""],[2,488.5,1008.7,36.4,30.0,2383.6,1683.7,"K3"],[2,853.6,858.8,17.5,10.0,2383.6,1683.7,"BP2"],[2,801.2,845.0,11.7,10.0,2383.6,1683.7,"97"],[2,798.0,903.2,11.7,10.0,2383.6,1683.7,"11"],[2,797.5,1008.7,36.4,30.0,2383.6,1683.7,"K4"],[2,741.1,1234.8,11.7,10.0,2383.6,1683.7,"95"],[2,740.5,1261.8,11.7,10.0,2383.6,1683.7,"63"],[2,706.0,1262.2,11.7,10.0,2383.6,1683.7,"62"],[2,783.3,1262.1,11.7,10.0,2383.6,1683.7,"98"],[2,837.1,1255.9,17.5,10.0,2383.6,1683.7,"BP3"],[2,685.4,1306.0,14.9,10.0,2383.6,1683.7,"42\""],[2,717.2,1305.2,11.7,10.0,2383.6,1683.7,"60"],[2,282.3,1343.3,29.3,10.1,2383.6,1683.7,"35 36"],[2,526.0,1338.6,11.7,10.0,2383.6,1683.7,"58"],[2,625.3,1334.4,14.9,10.0,2383.6,1683.7,"36\""],[2,791.8,1338.6,11.7,10.0,2383.6,1683.7,"59"],[2,497.4,1443.9,35.7,30.0,2383.6,1683.7,"B1"],[2,495.2,1564.0,11.7,10.0,2383.6,1683.7,"56"],[2,666.7,1568.2,14.9,10.0,2383.6,1683.7,"36\""],[2,625.0,1593.8,11.7,10.0,2383.6,1683.7,"55"],[2,796.4,1443.9,35.7,30.0,2383.6,1683.7,"B2"],[2,822.6,1564.0,11.7,10.0,2383.6,1683.7,"57"],[2,286.4,1552.7,12.0,100.8,2383.6,1683.7,"r e d a e H e v i e c e R \" 6 3"],[2,267.1,1561.3,10.0,92.3,2383.6,1683.7,"2 r e d a e H e v i e c e R \" 8 2"],[2,247.6,1586.9,12.0,2.8,2383.6,1683.7,"i"],[2,247.6,1574.1,12.0,67.2,2383.6,1683.7,"e p P r e f s n a r T"],[2,247.6,1644.3,12.0,17.8,2383.6,1683.7,"\" 8 2"],[2,217.8,1580.8,12.0,12.8,2383.6,1683.7,"e n"],[2,217.8,1593.6,12.0,5.5,2383.6,1683.7,"i l"],[2,217.8,1614.8,12.0,2.8,2383.6,1683.7,"i"],[2,217.8,1602.1,12.0,46.4,2383.6,1683.7,"e p p L G N"],[2,217.8,1651.4,12.0,10.9,2383.6,1683.7,"\" 8"],[2,328.9,1575.8,12.0,40.9,2383.6,1683.7,"R T S \" 2 4"],[2,308.5,1578.7,12.0,62.9,2383.6,1683.7,"E F E I L E R \" 2 3"],[2,384.7,1603.6,14.9,10.0,2383.6,1683.7,"42\""],[2,1207.0,595.9,14.9,10.0,2383.6,1683.7,"36\""],[2,1186.2,633.2,11.7,10.0,2383.6,1683.7,"75"],[2,1170.6,666.8,11.7,10.0,2383.6,1683.7,"67"],[2,1201.8,665.7,29.4,10.4,2383.6,1683.7,"66 74"],[2,1235.5,840.8,12.0,49.5,2383.6,1683.7,"1 R E D A E H"],[2,1235.5,893.3,12.0,17.8,2383.6,1683.7,"\" 2 4"],[2,1174.1,1089.5,11.7,10.0,2383.6,1683.7,"64"],[2,1173.3,1134.1,11.7,10.0,2383.6,1683.7,"65"],[2,1249.3,1090.5,11.7,10.0,2383.6,1683.7,"77"],[2,1251.1,1117.5,11.7,10.0,2383.6,1683.7,"76"],[2,1962.9,125.2,28.9,186.8,2383.6,1683.7,"Tank Tank no no K1 K1 K2 K2 K3 K3 K4 K4 R1 R1 R2 R2"],[2,1966.5,321.9,21.6,18.0,2383.6,1683.7,"R3"],[2,1966.5,350.3,21.6,18.0,2383.6,1683.7,"R4"],[2,1966.5,378.8,21.5,18.0,2383.6,1683.7,"B1"],[2,1966.5,407.3,21.5,18.0,2383.6,1683.7,"B2"],[2,2029.0,125.2,41.8,186.8,2383.6,1683.7,"Height Height M M 20 20 20 20 20 20 20 20 20 20 20 20"],[2,2037.6,321.9,21.1,18.0,2383.6,1683.7,"20"],[2,2037.6,350.3,21.1,18.0,2383.6,1683.7,"20"],[2,2037.6,378.8,21.1,18.0,2383.6,1683.7,"20"],[2,2037.6,407.3,21.1,18.0,2383.6,1683.7,"20"],[2,2091.7,125.2,54.7,186.8,2383.6,1683.7,"Diameter Diameter M M 74 74 74 74 74 74 74 74 74 74 74 74"],[2,2108.4,321.9,21.1,18.0,2383.6,1683.7,"74"],[2,2108.4,350.3,21.1,18.0,2383.6,1683.7,"74"],[2,2108.4,378.8,21.1,18.0,2383.6,1683.7,"74"],[2,2108.4,407.3,21.1,18.0,2383.6,1683.7,"74"],[2,2158.1,127.4,134.4,184.6,2383.6,1683.7,"Operation Operation Design Design Capacity M3 82000 78000"],[2,2163.5,321.9,123.7,18.0,2383.6,1683.7,"82000 78000"],[2,2163.5,350.3,123.7,18.0,2383.6,1683.7,"82000 78000"],[2,2163.5,378.8,123.7,18.0,2383.6,1683.7,"82000 78000"],[2,2162.2,407.3,129.1,50.8,2383.6,1683.7,"82000 78000 5,000,000 5,157,000 BBrl"],[2,1755.5,580.7,97.8,12.0,2383.6,1683.7,"8\" TO GAS HEATER"],[2,1754.4,601.8,65.9,12.0,2383.6,1683.7,"42\" RELIEFE"],[2,1813.6,611.3,43.9,12.0,2383.6,1683.7,"42\" STR"],[2,1691.2,621.8,73.3,12.0,2383.6,1683.7,"42\" HEADER2"],[2,1572.8,640.2,56.4,12.0,2383.6,1683.7,"RECYCLE 1"],[2,1635.8,648.7,59.5,12.0,2383.6,1683.7,"RECYCLE 2"],[2,1405.8,976.2,35.9,30.0,2383.6,1683.7,"R1"],[2,1404.3,1097.1,11.7,10.0,2383.6,1683.7,"22"],[2,1469.1,1132.6,11.7,10.0,2383.6,1683.7,"21"],[2,1509.7,1129.7,14.9,10.0,2383.6,1683.7,"36\""],[2,1409.8,1282.3,14.9,10.0,2383.6,1683.7,"32\""],[2,1421.3,1299.0,14.9,10.0,2383.6,1683.7,"30\""],[2,1401.3,1313.6,14.9,10.0,2383.6,1683.7,"36\""],[2,1470.2,1313.1,11.7,10.0,2383.6,1683.7,"25"],[2,1431.7,1347.1,11.7,10.0,2383.6,1683.7,"26"],[2,1541.4,1133.7,11.7,10.0,2383.6,1683.7,"31"],[2,1541.9,1169.3,11.7,10.0,2383.6,1683.7,"30"],[2,1541.9,1281.1,11.7,10.0,2383.6,1683.7,"33"],[2,1541.9,1314.8,11.7,10.0,2383.6,1683.7,"34"],[2,1730.3,976.2,35.9,30.0,2383.6,1683.7,"R2"],[2,1756.0,1099.1,11.7,10.0,2383.6,1683.7,"23"],[2,1565.9,1104.8,14.9,10.0,2383.6,1683.7,"36\""],[2,1573.1,1138.5,11.7,10.0,2383.6,1683.7,"99"],[2,1629.7,1130.6,14.9,10.0,2383.6,1683.7,"42\""],[2,1651.9,1132.6,11.7,10.0,2383.6,1683.7,"24"],[2,1667.7,1164.6,17.5,10.0,2383.6,1683.7,"BP4"],[2,1653.0,1308.6,11.7,10.0,2383.6,1683.7,"28"],[2,1627.4,1314.8,14.9,10.0,2383.6,1683.7,"42\""],[2,1578.8,1303.7,17.6,10.0,2383.6,1683.7,"100"],[2,1578.3,1341.5,14.9,10.0,2383.6,1683.7,"36\""],[2,1718.4,1303.6,17.5,10.0,2383.6,1683.7,"BP5"],[2,1707.4,1347.1,11.7,10.0,2383.6,1683.7,"27"],[2,1402.2,1448.2,36.0,30.0,2383.6,1683.7,"R3"],[2,1711.9,1448.2,36.0,30.0,2383.6,1683.7,"R4"],[2,1782.1,632.8,61.1,10.0,2383.6,1683.7,"42\" HEADER1"],[2,2079.1,1318.3,140.1,59.1,2383.6,1683.7,"PS 1 TANKS AREA"],[2,2079.1,1389.7,55.1,14.0,2383.6,1683.7,"دمحا دلخم"],[2,2134.2,1389.7,12.1,14.0,2383.6,1683.7,"م ."],[2,1858.9,1581.3,139.5,10.0,2383.6,1683.7,"32\" Relief Pipe of New Faw Pipe"],[3,22.0,109.9,112.7,59.2,1912.8,1342.8,"PS 1 TURBINES"],[3,22.0,181.4,55.1,14.0,1912.8,1342.8,"دمحا دلخم"],[3,77.1,181.4,12.1,14.0,1912.8,1342.8,"م ."],[3,679.4,142.9,57.7,12.0,1912.8,1342.8,"SLOP TANK"],[3,809.4,166.2,10.0,17.6,1912.8,1342.8,"6 5 1"],[3,843.7,174.2,17.6,10.0,1912.8,1342.8,"152"],[3,866.7,191.3,11.9,8.0,1912.8,1342.8,"24\""],[3,871.6,206.8,19.5,6.0,1912.8,1342.8,"30*24\""],[3,866.8,229.2,14.9,10.0,1912.8,1342.8,"30\""],[3,827.7,240.8,17.6,10.0,1912.8,1342.8,"155"],[3,1012.6,200.4,10.0,31.1,1912.8,1342.8,"W A F o T"],[3,1012.6,234.1,10.0,14.9,1912.8,1342.8,"\" 2 4"],[3,459.0,421.2,54.4,10.0,1912.8,1342.8,"COOLER FAN"],[3,459.0,531.7,54.4,10.0,1912.8,1342.8,"COOLER FAN"],[3,459.0,642.3,54.4,10.0,1912.8,1342.8,"COOLER FAN"],[3,565.5,357.8,22.9,14.0,1912.8,1342.8,"TP8"],[3,567.7,469.5,22.9,14.1,1912.8,1342.8,"TP7"],[3,693.9,327.9,11.7,10.0,1912.8,1342.8,"89"],[3,714.3,330.0,46.9,8.0,1912.8,1342.8,"28\" RECYCLE"],[3,708.7,350.5,11.7,10.0,1912.8,1342.8,"45"],[3,681.7,418.6,11.7,10.0,1912.8,1342.8,"49"],[3,681.9,437.0,11.7,10.0,1912.8,1342.8,"87"],[3,700.4,437.4,46.9,8.0,1912.8,1342.8,"28\" RECYCLE"],[3,705.8,464.3,11.7,10.0,1912.8,1342.8,"43"],[3,683.0,548.7,11.7,10.0,1912.8,1342.8,"85"],[3,700.4,551.4,46.9,8.0,1912.8,1342.8,"28\" RECYCLE"],[3,827.0,394.1,11.7,10.0,1912.8,1342.8,"83"],[3,789.2,405.8,17.6,10.0,1912.8,1342.8,"154"],[3,845.9,405.8,17.6,10.0,1912.8,1342.8,"150"],[3,767.2,450.6,17.6,10.0,1912.8,1342.8,"153"],[3,846.7,450.6,17.6,10.0,1912.8,1342.8,"151"],[3,826.1,496.0,11.7,10.0,1912.8,1342.8,"82"],[3,568.9,578.9,22.9,14.0,1912.8,1342.8,"TP6"],[3,705.5,578.4,11.7,10.0,1912.8,1342.8,"41"],[3,733.6,648.6,12.0,10.0,1912.8,1342.8,"R1"],[3,733.7,673.9,11.7,10.0,1912.8,1342.8,"38"],[3,734.1,714.2,11.7,10.0,1912.8,1342.8,"39"],[3,713.6,832.8,10.0,34.0,1912.8,1342.8,"R T S \" 2 4"],[3,808.4,693.8,11.7,10.0,1912.8,1342.8,"91"],[3,841.8,693.6,11.7,10.0,1912.8,1342.8,"90"],[3,794.4,758.3,10.0,10.5,1912.8,1342.8,"E F"],[3,794.4,768.8,10.0,36.4,1912.8,1342.8,"I L E R \" 2 4"],[3,1110.1,362.3,31.0,14.1,1912.8,1342.8,"TP10"],[3,1113.5,472.9,22.9,14.0,1912.8,1342.8,"TP9"],[3,980.8,342.9,14.9,10.0,1912.8,1342.8,"42\""],[3,970.6,357.9,14.9,10.0,1912.8,1342.8,"42\""],[3,1028.8,340.1,11.8,10.0,1912.8,1342.8,"B1"],[3,1029.9,357.1,11.8,10.0,1912.8,1342.8,"B2"],[3,977.7,405.9,8.0,44.8,1912.8,1342.8,"E L C Y C E R \" 6 3"],[3,962.8,453.9,13.4,9.0,1912.8,1342.8,"42\""],[3,963.5,469.4,10.6,9.0,1912.8,1342.8,"42"],[3,1009.5,385.6,11.6,10.0,1912.8,1342.8,"C3"],[3,1016.1,396.9,36.1,11.0,1912.8,1342.8,"28\" B4"],[3,1013.8,413.8,37.1,10.4,1912.8,1342.8,"42\" B3"],[3,1031.1,466.8,11.2,10.0,1912.8,1342.8,"A2"],[3,1009.9,496.0,39.1,23.9,1912.8,1342.8,"C2 28\" A3"],[3,1015.1,529.0,11.9,8.0,1912.8,1342.8,"42\""],[3,1037.8,526.6,11.2,10.0,1912.8,1342.8,"A4"],[3,956.3,567.6,11.6,10.0,1912.8,1342.8,"C5"],[3,992.5,567.9,11.6,10.0,1912.8,1342.8,"C4"],[3,1009.6,568.4,11.6,10.0,1912.8,1342.8,"C1"],[3,1010.5,638.9,10.0,30.3,1912.8,1342.8,"R T S O T"],[3,1010.5,671.7,10.0,14.9,1912.8,1342.8,"\" 2 4"],[3,977.7,644.8,8.0,44.8,1912.8,1342.8,"E L C Y C E R \" 6 3"],[3,962.0,659.7,8.0,44.8,1912.8,1342.8,"E L C Y C E R \" 6 3"],[3,1225.0,502.4,67.3,14.0,1912.8,1342.8,"SLOP TANK"],[3,1211.9,573.5,54.4,10.0,1912.8,1342.8,"COOLER FAN"],[3,1212.0,615.9,54.4,10.0,1912.8,1342.8,"COOLER FAN"],[3,1167.2,808.7,85.5,30.8,1912.8,1342.8,"GAS DRYER & HEATER SKID"],[3,586.3,902.2,72.6,30.8,1912.8,1342.8,"GAS DRYER SKID"],[3,898.3,949.3,25.6,10.0,1912.8,1342.8,"MOV2"],[3,951.7,949.3,28.1,10.0,1912.8,1342.8,"MOV 1"],[3,288.5,1041.4,61.0,22.0,1912.8,1342.8,"GAS DRYER & HEATER SKID"],[3,657.2,1041.3,29.2,10.0,1912.8,1342.8,"DRYER"],[3,751.8,1014.9,10.0,43.7,1912.8,1342.8,"2 R E D A E H"],[3,751.8,1061.0,10.0,14.9,1912.8,1342.8,"\" 2 4"],[3,778.0,1013.9,10.0,43.7,1912.8,1342.8,"1 R E D A E H"],[3,778.0,1060.1,10.0,14.9,1912.8,1342.8,"\" 2 4"],[3,1597.6,920.2,65.9,12.0,1912.8,1342.8,"To Cold Flare"],[3,1606.2,1160.4,107.2,12.0,1912.8,1342.8,"32\" OVERFLOW PIPE"],[4,293.6,373.1,54.9,10.0,1808.3,1059.7,"F22 42\"*48\""],[4,366.8,377.9,14.9,10.0,1808.3,1059.7,"48\""],[4,307.1,416.7,10.0,14.9,1808.3,1059.7,"\" 2 4"],[4,267.6,489.3,11.7,10.0,1808.3,1059.7,"21"],[4,494.8,484.1,12.0,10.0,1808.3,1059.7,"R2"],[4,494.9,502.5,12.0,10.0,1808.3,1059.7,"R3"],[4,507.3,523.3,16.3,10.0,1808.3,1059.7,"LP1"],[4,558.4,554.9,57.7,12.0,1808.3,1059.7,"SLOP TANK"],[4,652.5,401.7,14.9,10.0,1808.3,1059.7,"42\""],[4,869.6,397.6,54.9,10.0,1808.3,1059.7,"F23 42\"*48\""],[4,955.1,402.6,16.7,10.0,1808.3,1059.7,"F24"],[4,1077.9,390.4,16.7,10.0,1808.3,1059.7,"F25"],[4,1118.4,337.0,76.7,18.0,1808.3,1059.7,"METRING"],[4,1181.5,460.1,84.3,19.8,1808.3,1059.7,"CHEMICAL INJECTION UNIT"],[4,1379.1,436.7,16.7,10.0,1808.3,1059.7,"F26"],[4,1291.9,522.1,62.6,26.4,1808.3,1059.7,"48\" TO FAW Dead pipe"],[4,201.4,731.2,12.0,56.4,1808.3,1059.7,"E F I L E R \" 8 2"],[4,229.9,749.8,12.0,3.0,1808.3,1059.7,"I"],[4,229.9,728.5,12.0,98.8,1808.3,1059.7,"S E N B R U T R R m o r F"],[4,402.1,763.1,12.0,3.0,1808.3,1059.7,"I"],[4,402.1,741.9,12.0,76.8,1808.3,1059.7,"S E N B R U T A K N"],[4,402.1,818.7,12.0,3.0,1808.3,1059.7,"I"],[4,402.1,824.7,12.0,26.1,1808.3,1059.7,"m o r F"],[4,1062.0,589.1,17.6,10.0,1808.3,1059.7,"111"],[4,1101.0,808.7,12.0,51.7,1808.3,1059.7,"D e a d p p e"],[4,1101.0,844.9,12.0,2.8,1808.3,1059.7,"i"],[4,1115.4,804.0,12.0,64.0,1808.3,1059.7,"4 2 \" B Y P A S S"],[4,1561.3,105.8,88.1,80.1,1808.3,1059.7,"PS 1 AREA 37 دمحا دلخم"],[4,1616.5,171.9,12.1,14.0,1808.3,1059.7,"م ."],[4,1585.1,399.0,16.7,10.0,1808.3,1059.7,"F27"],[4,1557.3,428.5,16.7,10.0,1808.3,1059.7,"F28"],[4,1656.4,411.7,62.6,12.0,1808.3,1059.7,"48\" TO FAW"],[4,1635.2,469.8,76.1,12.0,1808.3,1059.7,"42\" From Zub2"],[4,1555.9,569.0,17.8,12.0,1808.3,1059.7,"48\""],[4,1529.8,603.9,16.7,10.0,1808.3,1059.7,"F29"],[4,1515.7,733.5,17.8,12.0,1808.3,1059.7,"48\""],[4,1448.2,783.3,17.8,12.0,1808.3,1059.7,"48\""],[4,1432.8,895.7,12.0,17.8,1808.3,1059.7,"3 2 \""],[4,1432.8,916.5,12.0,61.5,1808.3,1059.7,"T O T A N K R 4"],[4,1468.2,895.0,12.0,104.2,1808.3,1059.7,"3 2 \" O V E R F L O W P P E"],[4,1468.2,982.9,12.0,3.0,1808.3,1059.7,"I"]];

// ألوان الـ highlight — قابل للتعديل
const HL_NORMAL  = "rgba(250,204,21,0.50)";   // أصفر
const HL_ACTIVE  = "rgba(239,68,68,0.65)";    // أحمر للنتيجة الحالية
const HL_STROKE  = "#f59e0b";

interface MatchResult { page:number; gi:number; x:number; y:number; w:number; h:number; pW:number; pH:number; }
interface Props {
  url: string;
  jumpToPage?: number;
  initialSearch?: { query: string; id: string } | null;
  isSearchOpenExternally?: boolean;
  onSearchClose?: () => void;
  enableIndex?: boolean;
  preserveColors?: boolean;
}

const BASE_PAGE_WIDTH = 1400;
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

interface HdTileRect {
  page: number;
  left: number;
  top: number;
  width: number;
  height: number;
}

// ─────────────────────────────────────────────────────────────────────────────
const DiagramPdfViewer = forwardRef(({ url, jumpToPage, initialSearch, isSearchOpenExternally, onSearchClose, enableIndex = true, preserveColors = false }: Props, ref: React.Ref<any>) => {
  const { t } = useTranslation();

  const [numPages, setNumPages] = useState(0);
  const [pageSizes, setPageSizes] = useState<Record<number, { w: number; h: number }>>({});
  const [searchText, setSearchText] = useState("");
  const [matches, setMatches] = useState<MatchResult[]>([]);
  const [activeIdx, setActiveIdx] = useState(-1);
  const [isSearching, setIsSearching] = useState(false);
  const [focusedPage, setFocusedPage] = useState<number>(jumpToPage || 1);
  const [hdTile, setHdTile] = useState<HdTileRect | null>(null);
  const transformRef = useRef<any>(null);
  const wrapperContainerRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const pdfDocRef = useRef<any>(null);
  const tileCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const tileRenderTaskRef = useRef<any>(null);
  const tileJobIdRef = useRef(0);
  const zoomDebounceRef = useRef<number | null>(null);
  const hasAutoFittedRef = useRef(false);
  const lastJumpRef = useRef<number | undefined>(undefined);
  const pendingTileDrawRef = useRef<{ offscreen: HTMLCanvasElement; page: number } | null>(null);

  const cancelTileRender = useCallback(() => {
    tileJobIdRef.current += 1;
    if (tileRenderTaskRef.current) {
      try { tileRenderTaskRef.current.cancel(); } catch { /* ignore cancelled task */ }
      tileRenderTaskRef.current = null;
    }
  }, []);

  // Paint buffered offscreen canvas onto mounted live tile canvas atomically
  useEffect(() => {
    const pending = pendingTileDrawRef.current;
    const target = tileCanvasRef.current;
    if (!pending || !target || !hdTile || pending.page !== hdTile.page) return;
    pendingTileDrawRef.current = null;
    if (target.width !== pending.offscreen.width || target.height !== pending.offscreen.height) {
      target.width = pending.offscreen.width;
      target.height = pending.offscreen.height;
    }
    const ctx = target.getContext("2d");
    if (ctx) {
      ctx.clearRect(0, 0, target.width, target.height);
      ctx.drawImage(pending.offscreen, 0, 0);
    }
  }, [hdTile]);

  // Render just the visible viewport slice straight from PDF vectors at native device sharpness
  const renderHdViewportTile = useCallback(async () => {
    const doc = pdfDocRef.current;
    const container = wrapperContainerRef.current;
    if (!doc || !container || numPages <= 0) return;

    const cRect = container.getBoundingClientRect();
    if (cRect.width <= 0 || cRect.height <= 0) return;
    const cCenterY = cRect.top + cRect.height / 2;

    // Pick the page closest to the viewport center
    let closest = 1;
    let bestDist = Infinity;
    for (let i = 1; i <= numPages; i++) {
      const el = document.getElementById(`pdf-page-${i}`);
      if (!el) continue;
      const r = el.getBoundingClientRect();
      const dist = Math.abs((r.top + r.bottom) / 2 - cCenterY);
      if (dist < bestDist) {
        bestDist = dist;
        closest = i;
      }
    }
    setFocusedPage(closest);

    const pageEl = document.getElementById(`pdf-page-${closest}`);
    const baseCanvas = pageEl?.querySelector("canvas:not([data-hd-tile])") as HTMLCanvasElement | null;
    if (!pageEl || !baseCanvas) {
      setHdTile(null);
      return;
    }

    const pRect = pageEl.getBoundingClientRect();
    const pW = pageEl.offsetWidth || BASE_PAGE_WIDTH;
    const pH = pageEl.offsetHeight || 1000;
    if (pRect.width <= 0 || pRect.height <= 0 || pW <= 0 || pH <= 0) return;

    const nativeDpr = Math.min(3, window.devicePixelRatio || 1);
    const neededBackingW = pRect.width * nativeDpr;
    const currentBackingW = baseCanvas.width || pW;

    // Only activate HD tile when zoomed past the base canvas resolution
    if (neededBackingW <= currentBackingW * 1.12) {
      cancelTileRender();
      pendingTileDrawRef.current = null;
      setHdTile(null);
      return;
    }

    const visLeft = Math.max(cRect.left, pRect.left);
    const visTop = Math.max(cRect.top, pRect.top);
    const visRight = Math.min(cRect.right, pRect.right);
    const visBottom = Math.min(cRect.bottom, pRect.bottom);
    const visScreenW = visRight - visLeft;
    const visScreenH = visBottom - visTop;
    if (visScreenW < 4 || visScreenH < 4) {
      setHdTile(null);
      return;
    }

    const scaleX = pRect.width / pW;
    const scaleY = pRect.height / pH;

    // Cap tile canvas dimensions safely for ultra-wide/4K displays
    const maxTileSide = 3072;
    const dprBySide = maxTileSide / Math.max(visScreenW, visScreenH);
    const dpr = Math.max(1, Math.min(nativeDpr, dprBySide));

    const offsetX = Math.floor(((visLeft - pRect.left) / scaleX) * scaleX * dpr);
    const offsetY = Math.floor(((visTop - pRect.top) / scaleY) * scaleY * dpr);
    const canvasW = Math.min(maxTileSide, Math.ceil(visScreenW * dpr));
    const canvasH = Math.min(maxTileSide, Math.ceil(visScreenH * dpr));
    if (canvasW < 4 || canvasH < 4) return;

    const localLeft = offsetX / (scaleX * dpr);
    const localTop = offsetY / (scaleY * dpr);
    const localWidth = canvasW / (scaleX * dpr);
    const localHeight = canvasH / (scaleY * dpr);

    cancelTileRender();
    const jobId = tileJobIdRef.current;

    try {
      const pdfPage = await doc.getPage(closest);
      if (jobId !== tileJobIdRef.current) return;

      const baseVp = pdfPage.getViewport({ scale: 1 });
      const renderScale = (pW / baseVp.width) * scaleX * dpr;
      const viewport = pdfPage.getViewport({ scale: renderScale });

      const offscreen = document.createElement("canvas");
      offscreen.width = canvasW;
      offscreen.height = canvasH;
      const offCtx = offscreen.getContext("2d");
      if (!offCtx) return;

      offCtx.fillStyle = "#ffffff";
      offCtx.fillRect(0, 0, canvasW, canvasH);

      const renderTask = pdfPage.render({
        canvas: offscreen,
        canvasContext: offCtx,
        viewport,
        transform: [1, 0, 0, 1, -offsetX, -offsetY],
        background: "#ffffff",
      });
      tileRenderTaskRef.current = renderTask;

      await renderTask.promise;
      if (jobId !== tileJobIdRef.current) return;
      tileRenderTaskRef.current = null;

      pendingTileDrawRef.current = { offscreen, page: closest };
      setHdTile({
        page: closest,
        left: localLeft,
        top: localTop,
        width: localWidth,
        height: localHeight,
      });
    } catch (err: any) {
      if (err?.name !== "RenderingCancelledException") {
        // Leave base canvas visible on transient error
        tileRenderTaskRef.current = null;
      }
    }
  }, [numPages, cancelTileRender]);

  const scheduleTileRefresh = useCallback((delayMs = 150) => {
    if (zoomDebounceRef.current) window.clearTimeout(zoomDebounceRef.current);
    zoomDebounceRef.current = window.setTimeout(() => {
      void renderHdViewportTile();
    }, delayMs);
  }, [renderHdViewportTile]);

  const fitPageToView = useCallback((pageNum: number, animationMs = 0) => {
    const api = transformRef.current;
    const container = wrapperContainerRef.current;
    const el = document.getElementById(`pdf-page-${pageNum}`);
    if (!api || !container || !el) return;

    const cW = container.clientWidth;
    const cH = container.clientHeight;
    const pW = el.offsetWidth || BASE_PAGE_WIDTH;
    const pH = el.offsetHeight || 1000;
    if (cW <= 0 || cH <= 0 || pW <= 0 || pH <= 0) return;

    cancelTileRender();
    pendingTileDrawRef.current = null;
    setHdTile(null);

    const padding = 24;
    const fitScale = Math.max(0.15, Math.min(1.5, Math.min((cW - padding) / pW, (cH - padding) / pH)));
    api.zoomToElement(el, fitScale, animationMs);
    setFocusedPage(pageNum);
    scheduleTileRefresh(animationMs + 180);
  }, [cancelTileRender, scheduleTileRefresh]);

  useImperativeHandle(ref, () => ({
    zoomIn: () => {
      transformRef.current?.zoomIn(0.45);
      scheduleTileRefresh(320);
    },
    zoomOut: () => {
      transformRef.current?.zoomOut(0.45);
      scheduleTileRefresh(320);
    },
    resetTransform: () => fitPageToView(focusedPage || 1, 350),
  }));

  useEffect(() => {
    return () => {
      if (zoomDebounceRef.current) window.clearTimeout(zoomDebounceRef.current);
      cancelTileRender();
    };
  }, [cancelTileRender]);

  const handleTransformActivity = useCallback(() => {
    scheduleTileRefresh(150);
  }, [scheduleTileRefresh]);

  // Reset auto-fit and HD tile whenever document URL changes
  useEffect(() => {
    hasAutoFittedRef.current = false;
    lastJumpRef.current = undefined;
    pdfDocRef.current = null;
    cancelTileRender();
    pendingTileDrawRef.current = null;
    setHdTile(null);
    setPageSizes({});
    setFocusedPage(1);
  }, [url, cancelTileRender]);

  // focus management
  useEffect(() => {
    if (isSearchOpenExternally) {
      setTimeout(() => inputRef.current?.focus(), 150);
    }
  }, [isSearchOpenExternally]);

  // ── بحث فوري في JSON ────────────────────────────────────────────────────
  const doSearch = useCallback((q: string) => {
    if (!q || q.trim().length < 1) { setMatches([]); setActiveIdx(-1); return; }
    setIsSearching(true);
    const ql = q.toLowerCase().trim();
    
    // Escape regex special characters
    const escapedQ = ql.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

    // Use negative lookbehind and lookahead for strict whole word matching
    // We treat alphanumeric + common separators (._-) as part of the "word"
    const regex = new RegExp(`(?<![a-zA-Z0-9\u0600-\u06FF._\\-])${escapedQ}(?![a-zA-Z0-9\u0600-\u06FF._\\-])`, 'i');

    const res: MatchResult[] = [];
    PDF_INDEX.forEach((e, gi) => {
      const text = e[7].toLowerCase();
      if (regex.test(text))
        res.push({ page:e[0], gi, x:e[1], y:e[2], w:e[3], h:e[4], pW:e[5], pH:e[6] });
    });
    setMatches(res);
    setActiveIdx(res.length > 0 ? 0 : -1);
    setIsSearching(false);
  }, []);

  // ── توسيط دقيق على النتيجة ──────────────────────────────────────────────
  const centerOn = useCallback((m: MatchResult) => {
    if (!transformRef.current) return;
    const pageEl = document.getElementById(`pdf-page-${m.page}`);
    if (!pageEl) return;
    const wrapperEl: HTMLElement | null =
      transformRef.current.instance?.wrapperComponent
      ?? document.querySelector('.react-transform-wrapper');
    if (!wrapperEl) return;

    const state  = transformRef.current.state;
    const wRect  = wrapperEl.getBoundingClientRect();
    const pRect  = pageEl.getBoundingClientRect();
    const ratio  = pRect.width / m.pW;

    // موقع مركز الـ match بالـ pixels المرئية على الشاشة
    const mCX = pRect.left - wRect.left + (m.x + m.w / 2) * ratio;
    const mCY = pRect.top  - wRect.top  + (m.y + m.h / 2) * ratio;

    transformRef.current.setTransform(
      state.positionX + (wRect.width  / 2 - mCX),
      state.positionY + (wRect.height / 2 - mCY),
      state.scale, 700
    );
    hapticFeedback("heavy");
  }, []);

  const navigate = useCallback((dir: "next"|"prev") => {
    if (!matches.length) return;
    hapticFeedback("light");
    setActiveIdx(prev => {
      const next = dir === "next"
        ? (prev + 1) % matches.length
        : (prev - 1 + matches.length) % matches.length;
      setTimeout(() => centerOn(matches[next]), 50);
      return next;
    });
  }, [matches, centerOn]);

  // ── initialSearch من الخارج ──────────────────────────────────────────────
  useEffect(() => {
    if (initialSearch?.query && initialSearch.query.length >= 2) {
      setSearchText(initialSearch.query);
      doSearch(initialSearch.query);
    }
  }, [initialSearch?.id, initialSearch?.query]);

  // ── توسيط عند تغيّر النتيجة النشطة ─────────────────────────────────────
  useEffect(() => {
    if (activeIdx < 0 || !matches.length) return;
    const m = matches[activeIdx];
    const tryCenter = (attempt = 0) => {
      const el = document.getElementById(`pdf-page-${m.page}`);
      if (!el && attempt < 8) { setTimeout(() => tryCenter(attempt + 1), 200); return; }
      if (el) centerOn(m);
    };
    setTimeout(() => tryCenter(), 80);
  }, [activeIdx, matches]);

  // ── Auto-fit on initial load & jump to page ───────────────────────────────
  useEffect(() => {
    const targetPage = jumpToPage || 1;
    const isNewJump = jumpToPage !== undefined && jumpToPage !== lastJumpRef.current;
    if (numPages > 0 && pageSizes[targetPage] && (!hasAutoFittedRef.current || isNewJump)) {
      const animate = hasAutoFittedRef.current;
      hasAutoFittedRef.current = true;
      lastJumpRef.current = jumpToPage;
      setFocusedPage(targetPage);
      const t = window.setTimeout(() => {
        fitPageToView(targetPage, animate ? 450 : 0);
      }, 120);
      return () => window.clearTimeout(t);
    }
  }, [jumpToPage, numPages, pageSizes, fitPageToView]);

  return (
    <div className="flex flex-col h-full bg-transparent relative overflow-hidden group/canvas">
      {/* ── شريط البحث ── */}
      <div className="absolute top-4 left-0 right-0 z-50 px-2 pointer-events-none no-print">
        <AnimatePresence>
          {isSearchOpenExternally && (
            <motion.div
              initial={{ scale:0.95, opacity:0, y:-10 }}
              animate={{ scale:1, opacity:1, y:0 }}
              exit={{ scale:0.95, opacity:0, y:-10 }}
              onPointerDown={e => e.stopPropagation()}
              onMouseDown={e => e.stopPropagation()}
              className="w-full flex items-center gap-2 pointer-events-auto bg-white/95 dark:bg-slate-900/95 backdrop-blur-md border border-border/50 p-2 rounded-2xl shadow-2xl"
            >
              <div className="relative flex-1">
                <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground" />
                <Input
                  ref={inputRef}
                  placeholder={t("diagram.searchPlaceholder")}
                  className="h-10 w-full bg-slate-100/50 dark:bg-slate-800/50 border-primary/10 text-xs focus-visible:ring-primary pl-9 pr-8 rounded-xl"
                  value={searchText}
                  onChange={e => { setSearchText(e.target.value); doSearch(e.target.value); }}
                  onKeyDown={e => { if (e.key==="Enter") navigate("next"); }}
                />
                <div className="absolute right-2 top-1/2 -translate-y-1/2 flex items-center gap-1">
                  {isSearching && <Loader2 className="h-4 w-4 animate-spin text-primary" />}
                  {searchText && (
                    <Button variant="ghost" size="icon" className="h-6 w-6 rounded-md hover:bg-muted"
                      onMouseDown={e => e.preventDefault()} // prevent focus loss
                      onClick={() => { 
                        setSearchText(""); 
                        setMatches([]); 
                        setActiveIdx(-1); 
                        hapticFeedback("light");
                        inputRef.current?.focus();
                      }}>
                      <X className="h-3 w-3" />
                    </Button>
                  )}
                </div>
              </div>
              {matches.length > 0 && (
                <div className="flex items-center gap-1 bg-primary text-white rounded-xl px-2 h-10 shadow-lg shadow-primary/20">
                  <span className="text-[10px] font-black px-1 min-w-[3rem] text-center">
                    {activeIdx+1} / {matches.length}
                  </span>
                  <div className="flex gap-0.5 border-l border-white/20 pl-0.5">
                    <Button variant="ghost" size="icon" className="h-8 w-8 text-white hover:bg-white/20" onMouseDown={e => e.preventDefault()} onClick={() => navigate("prev")}><ChevronLeft className="h-4 w-4"/></Button>
                    <Button variant="ghost" size="icon" className="h-8 w-8 text-white hover:bg-white/20" onMouseDown={e => e.preventDefault()} onClick={() => navigate("next")}><ChevronRight className="h-4 w-4"/></Button>
                  </div>
                </div>
              )}
              <Button variant="ghost" size="icon" className="h-10 w-10 rounded-xl hover:bg-destructive/10 hover:text-destructive"
                onClick={() => { setSearchText(""); setMatches([]); setActiveIdx(-1); onSearchClose?.(); hapticFeedback("medium"); }}>
                <X className="h-5 w-5" />
              </Button>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* ── Viewer ── */}
      <div ref={wrapperContainerRef} className="flex-1 overflow-hidden relative touch-none">
        <TransformWrapper
          ref={transformRef}
          initialScale={0.5}
          minScale={0.12}
          maxScale={12}
          smooth
          limitToBounds={false}
          panning={{ velocityDisabled: false, activationKeys: [] }}
          wheel={{ step: 0.14 }}
          doubleClick={{ disabled: false, step: 0.8 }}
          onTransform={handleTransformActivity}
          onZoomStop={handleTransformActivity}
          onPanningStop={handleTransformActivity}
        >
          {() => (
            <TransformComponent
              wrapperStyle={{ width: "100%", height: "100%" }}
              contentStyle={{ width: "fit-content", height: "fit-content", display: "flex", justifyContent: "center" }}
            >
              <div className="p-8 sm:p-16 flex flex-col items-center gap-16">
                <Document
                  file={url}
                  onLoadSuccess={(doc) => {
                    pdfDocRef.current = doc;
                    setNumPages(doc.numPages);
                  }}
                  loading={
                    <div className="flex flex-col items-center justify-center p-20 gap-4">
                      <Loader2 className="h-10 w-10 animate-spin text-primary" />
                      <span className="text-[10px] font-black text-muted-foreground tracking-[0.2em] uppercase animate-pulse">
                        {t("diagram.loading")}
                      </span>
                    </div>
                  }
                  error={<div className="p-12 text-center text-destructive font-bold">{t("diagram.pdfErrorTitle")}</div>}
                >
                  {Array.from({ length: numPages }, (_, i) => {
                    const pageNum = i + 1;
                    const ps = pageSizes[pageNum];
                    const dispW = BASE_PAGE_WIDTH;
                    const dispH = ps ? (ps.h / ps.w) * dispW : 1000;
                    const nativeDpr = Math.min(2.5, window.devicePixelRatio || 1);
                    const baseSafeDpr = computeSafeDpr(dispW, dispH, Math.max(1.75, nativeDpr));

                    return (
                      <div key={pageNum} id={`pdf-page-${pageNum}`} className="relative mb-16 last:mb-0">
                        <Page
                          pageNumber={pageNum}
                          renderTextLayer={false}
                          renderAnnotationLayer={false}
                          renderMode="canvas"
                          canvasBackground="#ffffff"
                          width={dispW}
                          devicePixelRatio={baseSafeDpr}
                          onLoadSuccess={(page) => {
                            const vp = page.getViewport({ scale: 1 });
                            setPageSizes((prev) =>
                              prev[pageNum] ? prev : { ...prev, [pageNum]: { w: vp.width, h: vp.height } },
                            );
                          }}
                          className={
                            preserveColors
                              ? "diagram-page-preserve shadow-[0_30px_90px_-25px_rgba(0,0,0,0.4)] bg-white border border-border/50"
                              : "diagram-page-technical shadow-[0_40px_120px_-30px_rgba(0,0,0,0.5)] bg-white border border-border/50"
                          }
                        />
                        {/* Razor-sharp vector viewport tile overlay when zoomed past base resolution */}
                        {hdTile && hdTile.page === pageNum && (
                          <canvas
                            ref={tileCanvasRef}
                            data-hd-tile="true"
                            className={preserveColors ? "diagram-tile-preserve" : "diagram-tile-technical"}
                            style={{
                              position: "absolute",
                              left: hdTile.left,
                              top: hdTile.top,
                              width: hdTile.width,
                              height: hdTile.height,
                              pointerEvents: "none",
                              zIndex: 5,
                              backgroundColor: "#ffffff",
                            }}
                          />
                        )}
                        {/* SVG overlay — فقط لمخطط العمليات المفهرس */}
                        {enableIndex && (
                          <PageOverlay
                            page={pageNum}
                            matches={matches}
                            activeIdx={activeIdx}
                          />
                        )}
                      </div>
                    );
                  })}
                </Document>
              </div>
            </TransformComponent>
          )}
        </TransformWrapper>
      </div>

      <style dangerouslySetInnerHTML={{ __html: `
        .diagram-page-technical canvas, .diagram-page-preserve canvas { display:block; max-width:none; }
        .dark .diagram-page-technical canvas, .dark .diagram-tile-technical { filter:invert(0.9) hue-rotate(180deg) brightness(1.08) contrast(1.08) !important; }
        @keyframes pdf-pulse { 0%{transform:scale(0.6);opacity:0.9} 100%{transform:scale(2.2);opacity:0} }
      `}} />
    </div>
  );
});

// ─── SVG Overlay لكل صفحة ────────────────────────────────────────────────────
function PageOverlay({ 
  page, 
  matches, 
  activeIdx
}: { 
  page: number; 
  matches: MatchResult[]; 
  activeIdx: number; 
}) {
  // trigger re-render بعد رسم الصفحة
  const [tick, setTick] = useState(0);
  useEffect(() => {
    const t = setTimeout(() => setTick(v => v+1), 350);
    return () => clearTimeout(t);
  }, [page]);

  const pageEl = typeof document !== "undefined" ? document.getElementById(`pdf-page-${page}`) : null;
  // نستخدم offsetWidth بدلاً من getBoundingClientRect لتجنب أخطاء الزووم (CSS transform)
  const renderedW = (pageEl as HTMLElement)?.offsetWidth ?? 0;
  if (!renderedW) return null;

  const pageItems = PDF_INDEX.filter(e => e[0] === page);
  if (!pageItems.length) return null;

  const pdfW  = pageItems[0][5];
  const pdfH  = pageItems[0][6];
  const ratio = renderedW / pdfW;
  const svgH  = pdfH * ratio;

  // 1. النتائج الخاصة بهذه الصفحة من محرك البحث
  const hits = matches
    .map((m, mi) => ({ m, mi }))
    .filter(({ m }) => m.page === page);

  return (
    <svg
      style={{ position:"absolute", top:0, left:0, width:renderedW, height:svgH, pointerEvents:"none", zIndex:10, overflow:"visible" }}
      viewBox={`0 0 ${renderedW} ${svgH}`}
    >
      {/* رسم مؤشرات البحث التقليدية */}
      {hits.map(({ m, mi }) => {
        const isActive = mi === activeIdx;
        const rx = m.x * ratio - 2;
        const ry = m.y * ratio - 2;
        const rw = Math.max(m.w * ratio, 8) + 4;
        const rh = Math.max(m.h * ratio, 8) + 4;
        const cx = rx + rw / 2, cy = ry + rh / 2;
        return (
          <g key={m.gi}>
            <rect x={rx} y={ry} width={rw} height={rh}
              fill={isActive ? HL_ACTIVE : HL_NORMAL}
              stroke={HL_STROKE} strokeWidth={isActive ? 2 : 0.8} rx={3}
              style={{ filter: isActive ? "drop-shadow(0 0 5px rgba(239,68,68,0.85))" : "drop-shadow(0 0 2px rgba(245,158,11,0.4))" }}
            />
            {isActive && (
              <>
                <circle cx={cx} cy={cy} r={Math.max(rw,rh)/2+4}
                   fill="none" stroke="#ef4444" strokeWidth="1.5" opacity="0.7"
                   style={{ transformOrigin:`${cx}px ${cy}px`, animation:"pdf-pulse 1s infinite ease-out" }}
                />
                <text x={cx} y={ry-4} textAnchor="middle"
                   fontSize={Math.min(14, Math.max(8, rh))} fill="#dc2626" fontWeight="bold">▼</text>
              </>
            )}
          </g>
        );
      })}
    </svg>
  );
}

export default DiagramPdfViewer;
