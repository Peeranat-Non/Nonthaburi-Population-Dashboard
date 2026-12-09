package com.group3.nonthaburi.population.controller;

import com.group3.nonthaburi.population.model.DashboardView;
import com.group3.nonthaburi.population.model.PaginationView;
import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.service.PopulationDataProvider;
import com.group3.nonthaburi.population.service.PopulationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
public class PopulationController {
    private static final List<Integer> PAGE_LIMITS = List.of(20, 50, 100);
    private static final List<String> SEX_OPTIONS = List.of(PopulationFilter.ALL, "ชาย", "หญิง");
    private static final String DEMO_MODE_MESSAGE = "โหมดเดโม: ปิดการแก้ไขข้อมูล";

    private final PopulationService populationService;
    private final boolean demoMode;

    @Autowired
    public PopulationController(
            PopulationService populationService,
            @Value("${app.demo-mode:false}") boolean demoMode) {
        this.populationService = populationService;
        this.demoMode = demoMode;
    }

    public PopulationController(PopulationService populationService) {
        this(populationService, false);
    }

    @GetMapping("/")
    public String dashboard(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(required = false) String limit,
            @RequestParam(defaultValue = "1") String page,
            Model model) {
        String selectedYear = year == null || year.isBlank() ? PopulationFilter.ALL : year;
        addDashboardModel(model, new PopulationFilter(q, selectedYear, district, area, sex, parseLimit(limit)), page);
        return "dashboard";
    }

    @PostMapping("/reload")
    public String reload(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(required = false) String limit,
            @RequestParam(defaultValue = "1") String page,
            RedirectAttributes redirectAttributes) {
        PopulationDataProvider.LoadResult result;
        if (demoMode) {
            result = populationService.reloadIfFailed().orElseThrow(this::demoModeForbidden);
        } else {
            result = populationService.reload();
        }
        if (!result.usedSnapshotData()) {
            if (result.usedSampleData()) {
                redirectAttributes.addFlashAttribute("warning", "โหลดข้อมูล API ไม่สำเร็จ จึงแสดงข้อมูลตัวอย่าง");
            } else {
                redirectAttributes.addFlashAttribute(
                        "success", "โหลดข้อมูลสำเร็จ " + String.format("%,d", result.records().size()) + " รายการ");
            }
        }
        return redirect(new PopulationFilter(q, year, district, area, sex, parseLimit(limit)), page);
    }

    @PostMapping("/clear")
    public String clear(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(required = false) String limit,
            @RequestParam(defaultValue = "1") String page,
            RedirectAttributes redirectAttributes) {
        ensureWritable();
        populationService.clear();
        redirectAttributes.addFlashAttribute("success", "เคลียร์ข้อมูลเรียบร้อยแล้ว");
        return redirect(new PopulationFilter(q, year, district, area, sex, parseLimit(limit)), page);
    }

    @PostMapping("/records")
    public String addRecord(
            @RequestParam String year,
            @RequestParam String province,
            @RequestParam String area,
            @RequestParam String district,
            @RequestParam String age,
            @RequestParam String sex,
            @RequestParam String count,
            @RequestParam(name = "filterQuery", defaultValue = "") String query,
            @RequestParam(name = "filterYear", defaultValue = PopulationFilter.ALL) String filterYear,
            @RequestParam(name = "filterDistrict", defaultValue = PopulationFilter.ALL) String filterDistrict,
            @RequestParam(name = "filterArea", defaultValue = PopulationFilter.ALL) String filterArea,
            @RequestParam(name = "filterSex", defaultValue = PopulationFilter.ALL) String filterSex,
            @RequestParam(name = "filterLimit", required = false) String filterLimit,
            @RequestParam(name = "filterPage", defaultValue = "1") String filterPage,
            RedirectAttributes redirectAttributes) {
        ensureWritable();
        try {
            populationService.add(year, province, area, district, age, sex, Long.parseLong(count.trim()));
            redirectAttributes.addFlashAttribute("success", "เพิ่มข้อมูลสำเร็จ");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("error", exception.getMessage());
        }
        return redirect(new PopulationFilter(
                query, filterYear, filterDistrict, filterArea, filterSex, parseLimit(filterLimit)), filterPage);
    }

    @PostMapping("/records/{id}/delete")
    public String deleteRecord(
            @PathVariable long id,
            @RequestParam(name = "filterQuery", defaultValue = "") String query,
            @RequestParam(name = "filterYear", defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(name = "filterDistrict", defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(name = "filterArea", defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(name = "filterSex", defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(name = "filterLimit", required = false) String limit,
            @RequestParam(name = "filterPage", defaultValue = "1") String page,
            RedirectAttributes redirectAttributes) {
        ensureWritable();
        if (populationService.delete(id)) {
            redirectAttributes.addFlashAttribute("success", "ลบข้อมูลเรียบร้อยแล้ว");
        } else {
            redirectAttributes.addFlashAttribute("warning", "ไม่พบข้อมูลที่ต้องการลบ");
        }
        return redirect(new PopulationFilter(query, year, district, area, sex, parseLimit(limit)), page);
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(required = false) String limit) {
        String csv = populationService.exportCsv(
                new PopulationFilter(q, year, district, area, sex, parseLimit(limit)));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Nonthaburi_Population.csv\"")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    private void addDashboardModel(Model model, PopulationFilter filter, String page) {
        DashboardView dashboard = populationService.dashboard(filter, page);
        PaginationView pagination = dashboard.pagination();
        model.addAttribute("dashboard", dashboard);
        model.addAttribute("pagination", pagination);
        model.addAttribute("page", pagination.page());
        model.addAttribute("totalPages", pagination.totalPages());
        model.addAttribute("totalRows", pagination.totalRows());
        model.addAttribute("limit", pagination.limit());
        model.addAttribute("startRow", pagination.startRow());
        model.addAttribute("endRow", pagination.endRow());
        model.addAttribute("pageNumbers", pagination.pageItems());
        model.addAttribute("filter", filter);
        model.addAttribute("demoMode", demoMode);
        model.addAttribute("snapshotFallback", populationService.isUsingSnapshotData());
        model.addAttribute("loadFailed",
                populationService.loadStatus().state() == PopulationService.LoadState.FAILED);
        model.addAttribute("sourceUrl", populationService.sourceApiUrl());
        model.addAttribute("years", populationService.years());
        model.addAttribute("districts", populationService.districts());
        model.addAttribute("areas", populationService.areas(filter.district()));
        model.addAttribute("sexOptions", SEX_OPTIONS);
        model.addAttribute("pageLimits", PAGE_LIMITS);
    }

    private void ensureWritable() {
        if (demoMode) {
            throw demoModeForbidden();
        }
    }

    private ResponseStatusException demoModeForbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, DEMO_MODE_MESSAGE);
    }

    private String redirect(PopulationFilter filter, String requestedPage) {
        return redirect(filter, populationService.resolvePage(filter, requestedPage));
    }

    private String redirect(PopulationFilter filter, int page) {
        String location = UriComponentsBuilder.fromPath("/")
                .queryParam("q", filter.query())
                .queryParam("year", filter.year())
                .queryParam("district", filter.district())
                .queryParam("area", filter.area())
                .queryParam("sex", filter.sex())
                .queryParam("limit", filter.limit())
                .queryParam("page", page)
                .build()
                .encode()
                .toUriString();
        return "redirect:" + location;
    }

    private int parseLimit(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return 20;
        }
    }
}
