package com.app.trycatch.controller.experience;

import com.app.trycatch.dto.experience.ExperienceProgramDTO;
import com.app.trycatch.dto.member.AddressDTO;
import com.app.trycatch.repository.experience.AddressProgramDAO;
import com.app.trycatch.repository.experience.ExperienceProgramDAO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/experience")
@RequiredArgsConstructor
public class ExperienceController {

    private final ExperienceProgramDAO experienceProgramDAO;
    private final AddressProgramDAO addressProgramDAO;

    @GetMapping("/list")
    public String programList(Model model) {
        model.addAttribute("programs", experienceProgramDAO.findPublicList());
        return "experience/program-list";
    }

    @GetMapping("/program/{id}")
    public String programDetail(@PathVariable Long id, Model model) {
        ExperienceProgramDTO program = experienceProgramDAO.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "프로그램을 찾을 수 없습니다."));
        AddressDTO address = addressProgramDAO.findByExperienceProgramId(id).orElse(null);
        model.addAttribute("program", program);
        model.addAttribute("address", address);
        return "experience/program-detail";
    }
}
