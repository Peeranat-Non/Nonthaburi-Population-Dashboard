package com.group3.nonthaburi.population.controller;

import com.group3.nonthaburi.population.model.PopulationFilter;
import com.group3.nonthaburi.population.service.PopulationDataProvider;
import com.group3.nonthaburi.population.service.PopulationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
public class PopulationController {
    private static final List<Integer> PAGE_LIMITS = List.of(100, 500, 1000, 5000, -1);
    private static final List<String> SEX_OPTIONS = List.of(PopulationFilter.ALL, "ชาย", "หญิง");

    private final PopulationService populationService;

    public PopulationController(PopulationService populationService) {
        this.populationService = populationService;
    }

    @GetMapping("/")
    public String dashboard(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(defaultValue = "500") int limit,
            Model model) {
        addDashboardModel(model, new PopulationFilter(q, year, district, area, sex, limit));
        return "dashboard";
    }

    @PostMapping("/reload")
    public String reload(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(defaultValue = "500") int limit,
            RedirectAttributes redirectAttributes) {
        PopulationDataProvider.LoadResult result = populationService.reload();
        if (result.usedSampleData()) {
            redirectAttributes.addFlashAttribute("warning", "โหลดข้อมูล API ไม่สำเร็จ จึงแสดงข้อมูลตัวอย่าง");
        } else {
            redirectAttributes.addFlashAttribute(
                    "success", "โหลดข้อมูลสำเร็จ " + String.format("%,d", result.records().size()) + " รายการ");
        }
        return redirect(new PopulationFilter(q, year, district, area, sex, limit));
    }

    @PostMapping("/clear")
    public String clear(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(defaultValue = "500") int limit,
            RedirectAttributes redirectAttributes) {
        populationService.clear();
        redirectAttributes.addFlashAttribute("success", "เคลียร์ข้อมูลเรียบร้อยแล้ว");
        return redirect(new PopulationFilter(q, year, district, area, sex, limit));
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
            @RequestParam(name = "filterLimit", defaultValue = "500") int filterLimit,
            RedirectAttributes redirectAttributes) {
        try {
            populationService.add(year, province, area, district, age, sex, Long.parseLong(count.trim()));
            redirectAttributes.addFlashAttribute("success", "เพิ่มข้อมูลสำเร็จ");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("error", exception.getMessage());
        }
        return redirect(new PopulationFilter(query, filterYear, filterDistrict, filterArea, filterSex, filterLimit));
    }

    @PostMapping("/records/{id}/delete")
    public String deleteRecord(
            @PathVariable long id,
            @RequestParam(name = "filterQuery", defaultValue = "") String query,
            @RequestParam(name = "filterYear", defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(name = "filterDistrict", defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(name = "filterArea", defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(name = "filterSex", defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(name = "filterLimit", defaultValue = "500") int limit,
            RedirectAttributes redirectAttributes) {
        if (populationService.delete(id)) {
            redirectAttributes.addFlashAttribute("success", "ลบข้อมูลเรียบร้อยแล้ว");
        } else {
            redirectAttributes.addFlashAttribute("warning", "ไม่พบข้อมูลที่ต้องการลบ");
        }
        return redirect(new PopulationFilter(query, year, district, area, sex, limit));
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = PopulationFilter.ALL) String year,
            @RequestParam(defaultValue = PopulationFilter.ALL) String district,
            @RequestParam(defaultValue = PopulationFilter.ALL) String area,
            @RequestParam(defaultValue = PopulationFilter.ALL) String sex,
            @RequestParam(defaultValue = "500") int limit) {
        String csv = populationService.exportCsv(new PopulationFilter(q, year, district, area, sex, limit));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Nonthaburi_Population.csv\"")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    private void addDashboardModel(Model model, PopulationFilter filter) {
        model.addAttribute("dashboard", populationService.dashboard(filter));
        model.addAttribute("filter", filter);
        model.addAttribute("years", populationService.years());
        model.addAttribute("districts", populationService.districts());
        model.addAttribute("areas", populationService.areas(filter.district()));
        model.addAttribute("sexOptions", SEX_OPTIONS);
        model.addAttribute("pageLimits", PAGE_LIMITS);
    }

    private String redirect(PopulationFilter filter) {
        String location = UriComponentsBuilder.fromPath("/")
                .queryParam("q", filter.query())
                .queryParam("year", filter.year())
                .queryParam("district", filter.district())
                .queryParam("area", filter.area())
                .queryParam("sex", filter.sex())
                .queryParam("limit", filter.limit())
                .build()
                .encode()
                .toUriString();
        return "redirect:" + location;
    }
}
