package org.tg.telegram_bot.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.tg.telegram_bot.entity.DownloadMode;
import org.tg.telegram_bot.entity.VideoQuality;
import org.tg.telegram_bot.service.DownloadRequest;
import org.tg.telegram_bot.service.DownloadJobService;

@Controller
public class HomeController {

    private final DownloadJobService downloadJobService;

    public HomeController(DownloadJobService downloadJobService) {
        this.downloadJobService = downloadJobService;
    }

    @GetMapping("/")
    public String home(Model model, java.security.Principal principal) {
        if (!model.containsAttribute("downloadRequest")) {
            model.addAttribute("downloadRequest", new DownloadRequest());
        }
        model.addAttribute("history", downloadJobService.getHistoryView(principal.getName()));
        model.addAttribute("modes", DownloadMode.values());
        model.addAttribute("qualities", VideoQuality.values());
        return "home";
    }
}
