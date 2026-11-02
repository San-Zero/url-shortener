package com.urlshortener.backend.interfaces.rest;

import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;

@Schema(name = "Problem")
record ProblemSchema(URI type, String title, int status, String detail, URI instance) {}
