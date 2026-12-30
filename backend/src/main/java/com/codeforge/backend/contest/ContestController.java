package com.codeforge.backend.contest;

import com.codeforge.backend.submission.dto.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.security.Principal;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/contests")
public class ContestController {
    private final ContestService service;

    ContestController(ContestService service) {
        this.service = service;
    }

    @GetMapping
    public Page<ContestService.Summary> list(@RequestParam(defaultValue = "0") @Min(0) int page) {
        return service.list(page);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ContestService.Summary create(@Valid @RequestBody ContestService.Create input, Principal user) {
        return service.create(input, Long.parseLong(user.getName()));
    }

    @GetMapping("/{id}")
    public ContestService.Detail detail(@PathVariable long id, Principal user,
                                        @RequestParam(defaultValue = "true") boolean standings) {
        return service.detail(id, Long.parseLong(user.getName()), standings);
    }

    @PostMapping("/{id}/register")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(@PathVariable long id, Principal user) {
        service.register(id, Long.parseLong(user.getName()));
    }

    @PostMapping("/{id}/problems/{problem}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionResponse submit(@PathVariable long id, @PathVariable long problem,
                                     @Valid @RequestBody ClassSubmissionRequest input, Principal user) {
        return service.submit(id, problem, Long.parseLong(user.getName()), input);
    }

    @GetMapping("/{id}/problems/{problem}/submissions")
    public Page<SubmissionResponse> history(@PathVariable long id, @PathVariable long problem, Principal user,
                                            @RequestParam(defaultValue = "0") @Min(0) int page) {
        return service.history(id, problem, Long.parseLong(user.getName()), page);
    }

    @GetMapping("/{id}/submissions/{submission}")
    public SubmissionResponse submission(@PathVariable long id, @PathVariable long submission, Principal user) {
        return service.submission(id, Long.parseLong(user.getName()), submission);
    }

    @PostMapping("/{id}/problems/{problem}/rejudge")
    @PreAuthorize("hasRole('ADMIN')")
    public BulkRejudgeResult rejudge(@PathVariable long id, @PathVariable long problem) {
        return service.rejudge(id, problem);
    }
}
