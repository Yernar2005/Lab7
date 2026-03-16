package com.jwt.lab7.repository;

import com.jwt.lab7.model.RefreshToken;
import com.jwt.lab7.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends MongoRepository<RefreshToken, String> {
    Optional<RefreshToken> findByToken(String token);

    void deleteAllByUser(User user);
}
