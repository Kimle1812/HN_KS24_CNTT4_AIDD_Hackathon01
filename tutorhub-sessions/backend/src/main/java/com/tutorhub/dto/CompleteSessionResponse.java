package com.tutorhub.dto;

import com.tutorhub.model.TutoringSession;

public record CompleteSessionResponse(TutoringSession session, long studentPoints) {}
