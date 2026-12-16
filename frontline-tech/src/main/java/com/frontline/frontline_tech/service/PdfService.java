package com.frontline.frontline_tech.service;

import com.lowagie.text.pdf.BaseFont;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.model.Escala;
import com.frontline.frontline_tech.model.Louvor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.xhtmlrenderer.pdf.ITextRenderer;
import com.frontline.frontline_tech.repository.LouvorRepository;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class PdfService {

    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final String REUNIAO = "\\[(LIDERANÇA|EQUIPE|LIDERADOS)\\]";
    // Um arquivo por peso: no HTML da folha, font-family é o nome do arquivo
    private static final List<String> FONTES = List.of("anton", "archivo-500", "archivo-800", "archivo-expandido-900", "bricolage-500", "bricolage-800");

    @Autowired
    private TemplateEngine templateEngine;

    @Autowired
    private LouvorRepository louvorRepository;

    /** mes = "2026-12" na folha mensal, null na de um culto só; frontline = quem emite é da liderança do Frontline. */
    public byte[] gerarPdfEscala(List<Escala> escalas, String mes, boolean frontline) throws Exception {

        List<Louvor> bancoDeLouvores = louvorRepository.findAll();
        List<Map<String, Object>> escalasFormatadas = new ArrayList<>();
        boolean isIndividual = mes == null && escalas.size() == 1;

        for (Escala e : escalas) {
            Map<String, Object> map = new HashMap<>();
            map.put("titulo", e.getTitulo() != null ? e.getTitulo().replaceFirst(REUNIAO + "\\s*", "") : "Evento sem título");
            
            try {
                LocalDate dia = LocalDate.parse(String.valueOf(e.getData()));
                map.put("dia", String.format("%02d", dia.getDayOfMonth()));
                map.put("mes", dia.getMonth().getDisplayName(TextStyle.SHORT, PT).replace(".", ""));
                map.put("semana", dia.getDayOfWeek().getDisplayName(TextStyle.FULL, PT).replace("-feira", ""));
            } catch (DateTimeParseException semData) {
                map.put("dia", "--");
                map.put("mes", "");
                map.put("semana", "sem data");
            }

            Map<String, String> vocalMap = new LinkedHashMap<>();
            Map<String, String> bandaMap = new LinkedHashMap<>();

            if (e.getEquipe() != null) {
                String[] membrosStr = e.getEquipe().split("\n");
                for (String linha : membrosStr) {
                    if (linha.trim().isEmpty()) continue;

                    String nome = linha;
                    String funcao = "Membro";

                    if (linha.contains("(") && linha.contains(")")) {
                        int openIdx = linha.lastIndexOf("(");
                        int closeIdx = linha.lastIndexOf(")");
                        nome = linha.substring(0, openIdx).trim();
                        funcao = linha.substring(openIdx + 1, closeIdx).trim();
                    }

                    String funcLower = funcao.toLowerCase();
                    boolean isVocal = funcLower.contains("vocal") || funcLower.contains("ministr") ||
                            funcLower.contains("backing") || funcLower.contains("voz");

                    Map<String, String> targetMap = isVocal ? vocalMap : bandaMap;

                    if (targetMap.containsKey(nome)) {
                        targetMap.put(nome, targetMap.get(nome) + ", " + funcao);
                    } else {
                        targetMap.put(nome, funcao);
                    }
                }
            }

            List<Map<String, String>> vocal = new ArrayList<>();
            for (Map.Entry<String, String> entry : vocalMap.entrySet()) {
                Map<String, String> m = new HashMap<>();
                m.put("nome", entry.getKey());
                m.put("funcao", entry.getValue());
                vocal.add(m);
            }

            List<Map<String, String>> banda = new ArrayList<>();
            for (Map.Entry<String, String> entry : bandaMap.entrySet()) {
                Map<String, String> m = new HashMap<>();
                m.put("nome", entry.getKey());
                m.put("funcao", entry.getValue());
                banda.add(m);
            }
            
            // Essa lista é para a Comunicação, Recepção etc, que não divide em Banda e Vocal
            List<Map<String, String>> equipeGeral = new ArrayList<>();
            equipeGeral.addAll(vocal);
            equipeGeral.addAll(banda);
            map.put("equipeGeral", equipeGeral);

            map.put("vocal", vocal);
            map.put("banda", banda);

            List<Map<String, String>> repertorioList = new ArrayList<>();
            if (e.getRepertorio() != null && !e.getRepertorio().trim().isEmpty()) {
                String[] musicasStr = e.getRepertorio().split("\n");
                for (String linha : musicasStr) {
                    if (linha.trim().isEmpty()) continue;

                    String tituloMusica = linha;
                    String tom = "";

                    if (linha.contains("(") && linha.contains(")")) {
                        int openIdx = linha.lastIndexOf("(");
                        int closeIdx = linha.lastIndexOf(")");
                        tituloMusica = linha.substring(0, openIdx).trim();
                        tom = linha.substring(openIdx + 1, closeIdx).trim();
                    }

                    Map<String, String> m = new HashMap<>();
                    m.put("titulo", tituloMusica);
                    m.put("tom", tom);

                    String finalTitulo = tituloMusica;
                    Louvor louvorOficial = bancoDeLouvores.stream()
                            .filter(l -> l.getTitulo().equalsIgnoreCase(finalTitulo))
                            .findFirst()
                            .orElse(null);

                    if (louvorOficial != null) {
                        m.put("bpm", louvorOficial.getBpm() != null ? String.valueOf(louvorOficial.getBpm()) : "--");
                        m.put("compasso", louvorOficial.getCompasso() != null ? louvorOficial.getCompasso() : "--");
                        m.put("linkCifra", louvorOficial.getLinkCifra() != null ? louvorOficial.getLinkCifra() : "");
                        m.put("linkYoutube", louvorOficial.getLinkYoutube() != null ? louvorOficial.getLinkYoutube() : "");
                        m.put("linkVs", louvorOficial.getLinkVs() != null ? louvorOficial.getLinkVs() : "");
                        m.put("linkLetra", louvorOficial.getLinkLetra() != null ? louvorOficial.getLinkLetra() : "");
                    } else {
                        m.put("bpm", "--"); m.put("compasso", "--");
                        m.put("linkCifra", ""); m.put("linkYoutube", ""); m.put("linkVs", "");
                        m.put("linkLetra", "");
                    }

                    repertorioList.add(m);
                }
            }
            map.put("repertorio", repertorioList);

            escalasFormatadas.add(map);
        }

        Context context = new Context();
        context.setVariable("escalas", escalasFormatadas);
        context.setVariable("isIndividual", isIndividual);

        String chave = escalas.isEmpty() ? "BEONE:LOUVOR" : chaveOuLouvor(escalas.get(0).getDepartamento());
        String marca = marcaPara(chave, frontline);
        context.setVariable("marca", marca);
        context.setVariable("unidade", CatalogoUnidades.unidadeDe(chave).nome());
        context.setVariable("ministerio", CatalogoUnidades.unidadeDe(chave).ministerios().stream()
                .filter(m -> m.chave().equals(CatalogoUnidades.ministerioDe(chave))).map(CatalogoUnidades.Ministerio::nome)
                .findFirst().orElse(CatalogoUnidades.ministerioDe(chave)));
        context.setVariable("louvor", CatalogoUnidades.ministerioDe(chave).equals("LOUVOR"));
        context.setVariable("gerado", LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        context.setVariable("periodo", mes == null ? null : YearMonth.parse(mes).format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT)));

        String html = templateEngine.process("template-pdf", context);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        ITextRenderer renderer = new ITextRenderer();
        for (String f : FONTES)
            renderer.getFontResolver().addFont(getClass().getResource("/fonts-pdf/" + f + ".ttf").toString(), f,
                    BaseFont.IDENTITY_H, BaseFont.EMBEDDED, null);
        renderer.setDocumentFromString(html);
        renderer.layout();
        renderer.createPDF(outputStream);

        return outputStream.toByteArray();
    }

    private static String chaveOuLouvor(String dept) {
        return dept == null || dept.isBlank() ? "BEONE:LOUVOR" : dept;
    }

    /** Visual da folha: o da unidade, ou o do Frontline quando quem emite é da liderança dele. */
    public static String marcaPara(String departamento, boolean frontline) {
        return frontline ? "marca-frontline" : CatalogoUnidades.unidadeDe(chaveOuLouvor(departamento)).marca();
    }

    /** Reunião (liderança, equipe ou liderados) não é culto: fica fora da folha do mês. */
    public static boolean ehReuniao(String titulo) {
        return titulo != null && titulo.matches("(?s).*" + REUNIAO + ".*");
    }
}
