package com.tutorhub.dto;

import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.TutoringSession;
import java.util.List;

public record ExtendSessionResponse(TutoringSession session, int fee, List<SessionExtension> history) {}
