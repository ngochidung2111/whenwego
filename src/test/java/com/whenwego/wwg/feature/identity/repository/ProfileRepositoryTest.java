package com.whenwego.wwg.feature.identity.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import com.whenwego.wwg.feature.identity.entity.Profile;
import com.whenwego.wwg.feature.identity.entity.User;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:profile-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ProfileRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Test
    void saveNewProfileUsesItsUsersIdAsPrimaryKey() {
        User user = userRepository.saveAndFlush(new User("test@example.com", "hashed-password", "ACTIVE"));
        Profile profile = new Profile(user, "Test User");

        assertThat(profile.getUserId()).isNull();

        Profile savedProfile = profileRepository.saveAndFlush(profile);

        assertThat(savedProfile.getUserId()).isEqualTo(user.getId());
        assertThat(profileRepository.findByUserId(user.getId())).contains(savedProfile);
    }
}
