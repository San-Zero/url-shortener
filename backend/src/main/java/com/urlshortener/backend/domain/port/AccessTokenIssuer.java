package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.User;

public interface AccessTokenIssuer {
    String issue(User user);
}
