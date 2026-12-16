// Planilha de presença em Excel (.xlsx) montada no navegador, sem biblioteca: o arquivo é um zip de XMLs.
// Entrada: o que planilhaDePresenca() devolve, mais os eventos do mês e os textos do topo.
(function () {
  const SITUACAO = { 'Foi': 5, 'Faltou': 6, 'Avisou que não ia': 7, 'Vai': 8, 'Sem resposta': 9 }; // estilo de cada uma
  const SEMANA = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'];

  const xml = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]))
    .replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/g, ''); // caracteres que o Excel recusa
  const coluna = n => (n >= 26 ? coluna(Math.floor(n / 26) - 1) : '') + String.fromCharCode(65 + (n % 26));
  const texto = (ref, v, s) => `<c r="${ref}" t="inlineStr" s="${s}"><is><t xml:space="preserve">${xml(v)}</t></is></c>`;
  const numero = (ref, v, s) => `<c r="${ref}" s="${s}"><v>${v}</v></c>`;

  // Fontes: Archivo, a do texto do site (sem ela instalada, o Excel usa a padrão dele)
  const ESTILOS = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="10">
<font><sz val="10"/><color rgb="FF141414"/><name val="Archivo"/></font>
<font><b/><sz val="16"/><color rgb="FF141414"/><name val="Archivo"/></font>
<font><sz val="10"/><color rgb="FF5C5547"/><name val="Archivo"/></font>
<font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Archivo"/></font>
<font><b/><sz val="10"/><color rgb="FF141414"/><name val="Archivo"/></font>
<font><b/><sz val="10"/><color rgb="FF1E6B3A"/><name val="Archivo"/></font>
<font><b/><sz val="10"/><color rgb="FFA3261B"/><name val="Archivo"/></font>
<font><b/><sz val="10"/><color rgb="FF7A5600"/><name val="Archivo"/></font>
<font><b/><sz val="10"/><color rgb="FF1546D8"/><name val="Archivo"/></font>
<font><sz val="10"/><color rgb="FF5C5547"/><name val="Archivo"/></font>
</fonts>
<fills count="8">
<fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF141414"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFE3F4E8"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFFBE3E1"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFFFF1CC"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFE4EBFF"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFF1EFEA"/></patternFill></fill>
</fills>
<borders count="2"><border/><border><left style="thin"><color rgb="FFD9D5CC"/></left><right style="thin"><color rgb="FFD9D5CC"/></right><top style="thin"><color rgb="FFD9D5CC"/></top><bottom style="thin"><color rgb="FFD9D5CC"/></bottom></border></borders>
<cellStyleXfs count="1"><xf/></cellStyleXfs>
<cellXfs count="15">
<xf/>
<xf fontId="1" applyFont="1"/>
<xf fontId="2" applyFont="1"/>
<xf fontId="3" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
<xf fontId="4" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
<xf fontId="5" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf fontId="6" fillId="4" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf fontId="7" fillId="5" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf fontId="8" fillId="6" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf fontId="9" fillId="7" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf borderId="1" applyBorder="1"/>
<xf fontId="4" borderId="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf numFmtId="9" fontId="4" borderId="1" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf fontId="3" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
<xf fontId="4" applyFont="1"/>
</cellXfs>
</styleSheet>`;

  /** { titulo, subtitulo, eventos: [{ data, titulo }], linhas: [[nome, ...situações, foi, faltou, avisou]] } → bytes do .xlsx */
  function planilhaXlsx({ titulo, subtitulo, eventos, linhas }) {
    const n = eventos.length, TOPO = 4; // a tabela começa na linha 4
    const cab = ['Pessoa', ...eventos.map(ev => {
      const [a, m, d] = ev.data.split('-').map(Number);
      return `${SEMANA[new Date(a, m - 1, d).getDay()]} ${ev.data.slice(8, 10)}/${ev.data.slice(5, 7)}\n${ev.titulo}`;
    }), 'Foi', 'Faltou', 'Avisou que não ia', 'Presença'];
    const rows = [
      `<row r="1" ht="24" customHeight="1">${texto('A1', titulo, 1)}</row>`,
      `<row r="2">${texto('A2', subtitulo, 2)}</row>`,
      `<row r="${TOPO}" ht="42" customHeight="1">${cab.map((v, i) => texto(coluna(i) + TOPO, v, i ? 3 : 13)).join('')}</row>`,
    ];
    linhas.forEach((l, k) => {
      const r = TOPO + 1 + k, [foi, faltou, avisou] = l.slice(n + 1);
      const celulas = [texto('A' + r, l[0], 4)];
      for (let i = 0; i < n; i++) {
        const s = l[i + 1], ref = coluna(i + 1) + r;
        celulas.push(s ? texto(ref, s, SITUACAO[s] || 10) : `<c r="${ref}" s="10"/>`); // vazio: não foi chamado
      }
      [foi, faltou, avisou].forEach((v, j) => celulas.push(numero(coluna(n + 1 + j) + r, v, 11)));
      const ref = coluna(n + 4) + r; // presença: de quem já teve evento, foi ÷ (foi + faltou)
      celulas.push(foi + faltou ? numero(ref, foi / (foi + faltou), 12) : `<c r="${ref}" s="10"/>`);
      rows.push(`<row r="${r}" ht="20" customHeight="1">${celulas.join('')}</row>`);
    });
    // Legenda: cada situação com a cor dela (a cor nunca vem sozinha: a célula tem o texto)
    let r = TOPO + linhas.length + 2;
    rows.push(`<row r="${r}">${texto('A' + r, 'Legenda', 14)}</row>`);
    [['Foi', 'esteve lá (ninguém marcou falta)'], ['Faltou', 'a liderança marcou falta'], ['Avisou que não ia', 'respondeu que não ia'],
     ['Vai', 'confirmou presença (data futura)'], ['Sem resposta', 'ainda não respondeu (data futura)'], ['', 'em branco: não foi chamado']]
      .forEach(([s, o]) => { r++; rows.push(`<row r="${r}">${s ? texto('A' + r, s, SITUACAO[s]) : `<c r="A${r}" s="10"/>`}${texto('B' + r, o, 2)}</row>`); });

    const larguras = [`<col min="1" max="1" width="28" customWidth="1"/>`,
      n ? `<col min="2" max="${n + 1}" width="17" customWidth="1"/>` : '',
      `<col min="${n + 2}" max="${n + 4}" width="11" customWidth="1"/>`, `<col min="${n + 5}" max="${n + 5}" width="11" customWidth="1"/>`].join('');
    const folha = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>
<sheetViews><sheetView workbookViewId="0" showGridLines="0"><pane xSplit="1" ySplit="${TOPO}" topLeftCell="B${TOPO + 1}" activePane="bottomRight" state="frozen"/></sheetView></sheetViews>
<sheetFormatPr defaultRowHeight="15"/><cols>${larguras}</cols><sheetData>${rows.join('')}</sheetData>
<pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.3" footer="0.3"/><pageSetup orientation="landscape" fitToWidth="1" fitToHeight="0"/></worksheet>`;

    return zip({
      '[Content_Types].xml': `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>`,
      '_rels/.rels': `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>`,
      'xl/workbook.xml': `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Presença" sheetId="1" r:id="rId1"/></sheets></workbook>`,
      'xl/_rels/workbook.xml.rels': `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>`,
      'xl/worksheets/sheet1.xml': folha,
      'xl/styles.xml': ESTILOS,
    });
  }

  // Zip sem compressão (o formato .xlsx aceita): cabeçalho de cada arquivo + índice no fim
  const CRC = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
  const crc32 = b => { let c = -1; for (const x of b) c = CRC[(c ^ x) & 255] ^ (c >>> 8); return (c ^ -1) >>> 0; };
  function zip(arquivos) {
    const enc = new TextEncoder(), partes = [], indice = [];
    let pos = 0;
    const bytes = (...campos) => { const out = []; campos.forEach(([v, t]) => { for (let i = 0; i < t; i++) out.push((v >>> (8 * i)) & 255); }); return Uint8Array.from(out); };
    Object.entries(arquivos).forEach(([nome, conteudo]) => {
      const n = enc.encode(nome), d = enc.encode(conteudo), c = crc32(d);
      const comum = [[20, 2], [0x0800, 2], [0, 2], [0, 2], [0x21, 2], [c, 4], [d.length, 4], [d.length, 4], [n.length, 2], [0, 2]]; // 0x0800: nomes em UTF-8
      partes.push(bytes([0x04034b50, 4], ...comum), n, d);
      indice.push(bytes([0x02014b50, 4], [20, 2], ...comum, [0, 2], [0, 2], [0, 2], [0, 4], [pos, 4]), n);
      pos += 30 + n.length + d.length;
    });
    const tamIndice = indice.reduce((s, p) => s + p.length, 0), qtd = Object.keys(arquivos).length;
    const fim = bytes([0x06054b50, 4], [0, 2], [0, 2], [qtd, 2], [qtd, 2], [tamIndice, 4], [pos, 4], [0, 2]);
    const tudo = new Uint8Array(pos + tamIndice + fim.length);
    let o = 0; [...partes, ...indice, fim].forEach(p => { tudo.set(p, o); o += p.length; });
    return tudo;
  }

  window.planilhaXlsx = planilhaXlsx;
})();
