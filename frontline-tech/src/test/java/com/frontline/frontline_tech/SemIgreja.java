package com.frontline.frontline_tech;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.repository.IgrejaRepository;

import static org.mockito.Mockito.mock;

/** Para os testes que montam o controlador na mão, sem banco. */
final class SemIgreja {
    static final AreasLigadas TUDO_LIGADO = new AreasLigadas(mock(IgrejaRepository.class));
}
