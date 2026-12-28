package com.frontline.frontline_tech;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

import java.lang.annotation.*;

/** Sistema inteiro num MySQL deste computador, num banco só dos testes: criado ao começar e apagado no fim. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/beone_teste_automatico?createDatabaseIfNotExist=true&serverTimezone=UTC",
        "spring.jpa.hibernate.ddl-auto=create-drop", "api.security.token.secret=teste-local", "app.senha-inicial="})
@interface BancoDeTeste {}
