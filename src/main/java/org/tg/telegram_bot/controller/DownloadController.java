package org.tg.telegram_bot.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.tg.telegram_bot.service.DownloadRequest;
import org.tg.telegram_bot.service.DownloadJobService;
import org.tg.telegram_bot.service.DownloadJobView;
import org.tg.telegram_bot.service.VideoDownloadException;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;

@Controller
public class DownloadController {

    private final DownloadJobService downloadJobService;

    public DownloadController(DownloadJobService downloadJobService) {
        this.downloadJobService = downloadJobService;
    }

    @PostMapping("/download")
    public Object download(@Valid @ModelAttribute("downloadRequest") DownloadRequest request,
                           BindingResult bindingResult,
                           Model model,
                           Principal principal,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateHomeModel(model, principal);
            return "home";
        }

        try {
            var job = downloadJobService.createJob(principal.getName(), request);
            redirectAttributes.addFlashAttribute("successMessage", "Задача #" + job.getId() + " создана");
            return "redirect:/";
        } catch (VideoDownloadException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateHomeModel(model, principal);
            return "home";
        }
    }

    @GetMapping("/api/jobs")
    @ResponseBody
    public List<DownloadJobView> jobs(Principal principal) {
        return downloadJobService.getHistoryView(principal.getName());
    }

    @PostMapping("/history/clear")
    public String clearHistory(Principal principal, RedirectAttributes redirectAttributes) {
        downloadJobService.clearHistory(principal.getName());
        redirectAttributes.addFlashAttribute("successMessage", "История очищена");
        return "redirect:/";
    }

    @PostMapping("/download/{id}/retry")
    public String retry(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
        var job = downloadJobService.retryJob(id, principal.getName());
        redirectAttributes.addFlashAttribute("successMessage", "Задача #" + job.getId() + " создана");
        return "redirect:/";
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> file(@PathVariable Long id, Principal principal) {
        try {
            var payload = downloadJobService.consumeDownload(id, principal.getName());

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.fileName() + "\"")
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(payload.contentLength()))
                    .body(payload.content());
        } catch (VideoDownloadException ex) {
            return ResponseEntity.status(409)
                    .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                    .body(ex.getMessage().getBytes(StandardCharsets.UTF_8));
        }
    }

    private void populateHomeModel(Model model, Principal principal) {
        model.addAttribute("history", downloadJobService.getHistoryView(principal.getName()));
    }
}
