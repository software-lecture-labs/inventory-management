package com.inventory.config;

import com.inventory.dto.AuthDtos;
import com.inventory.model.Role;
import com.inventory.model.User;
import com.inventory.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * Uygulama ilk açıldığında hiç yönetici yoksa bir yönetici hesabı oluşturur.
 * <p>
 * Şifre ADMIN_PASSWORD'den gelir ve varsayılanı yoktur: bilinen bir şifreyle açılan sunucuda, şifreyi bilen
 * biri gerçek yöneticiden önce girip hesabı ele geçirebilirdi. Yönetici oluşturulması gerekirken şifre tanımlı
 * değilse, şifre kuralına uymuyorsa veya eskiden repoda yayımlanan varsayılan şifreyse uygulama açılmaz.
 * Sistemde zaten yönetici varsa ADMIN_PASSWORD gerekmez.
 * <p>
 * Şifre .env dosyasında düz metin durduğu için yönetici ilk girişte yine de yeni şifresini belirlemeden
 * uygulamayı kullanamaz. Bu ilk şifrenin süresi dolmaz.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    /** Eskiden application.properties'te varsayılan olarak duran, git geçmişinde herkese açık şifre. */
    private static final Set<String> PUBLISHED_PASSWORDS = Set.of("Admin123!");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean forcePasswordChange;

    public DataInitializer(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.admin.email}") String adminEmail,
                           @Value("${app.admin.password:}") String adminPassword,
                           @Value("${app.admin.force-password-change:true}") boolean forcePasswordChange) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.forcePasswordChange = forcePasswordChange;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        validatePassword(adminPassword);

        User admin = new User();
        admin.setFirstName("Sistem");
        admin.setLastName("Yöneticisi");
        admin.setEmail(adminEmail.trim().toLowerCase(Locale.ROOT));
        admin.setPhone("0000000000");
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        // temporaryPasswordExpiresAt bilerek boş: ilk şifrenin süresi dolmaz, sadece değiştirilmesi zorunludur
        admin.setMustChangePassword(forcePasswordChange);
        userRepository.save(admin);

        log.info("Varsayılan yönetici hesabı oluşturuldu: {}", adminEmail);
    }

    private static void validatePassword(String password) {
        String hint = " Sistemde henüz yönetici olmadığı için ilk yönetici hesabı oluşturulacak;"
                + " backend/.env dosyasına ADMIN_PASSWORD=... yazın.";
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("ADMIN_PASSWORD tanımlı değil." + hint);
        }
        if (PUBLISHED_PASSWORDS.contains(password)) {
            throw new IllegalStateException("ADMIN_PASSWORD, repoda herkese açık yayımlanmış eski varsayılan şifre." + hint);
        }
        if (!password.matches(AuthDtos.PASSWORD_REGEX)) {
            throw new IllegalStateException("ADMIN_PASSWORD şifre kuralına uymuyor: en az 8 karakter; büyük harf,"
                    + " küçük harf ve özel karakter içermelidir." + hint);
        }
    }
}
