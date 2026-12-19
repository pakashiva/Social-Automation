package com.chloros.usermanagement.web;

import com.chloros.usermanagement.repository.TrainingSessionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TrainingController {

    private final TrainingSessionRepository trainings;

    public TrainingController(TrainingSessionRepository trainings) {
        this.trainings = trainings;
    }

    @GetMapping("/training")
    public String training(Model model) {
        model.addAttribute("trainings", trainings.findAllByOrderByDateDesc());
        return "training";
    }
}
