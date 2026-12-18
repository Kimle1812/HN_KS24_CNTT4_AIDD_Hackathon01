package com.tutorhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record ExtendSessionRequest(JsonNode extraHours) {}
