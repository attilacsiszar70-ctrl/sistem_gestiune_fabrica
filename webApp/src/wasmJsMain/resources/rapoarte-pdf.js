// Desenează paginile rapoartelor ca PDF adevărat, cu aceleași fonturi pentru măsurare și pentru scriere.
import { jsPDF } from 'jspdf';

const FONTURI = { regular: 'roboto-regular', bold: 'roboto-bold', simboluri: 'simboluri' };
const continut = {};
let masura;

function cuFonturi(doc) {
  for (const f in FONTURI) {
    doc.addFileToVFS(f + '.ttf', continut[f]);
    doc.addFont(f + '.ttf', f, 'normal');
  }
  return doc;
}

export function pregatestePdf(gata) {
  Promise.all(Object.entries(FONTURI).map(async ([f, fisier]) => {
    const octeti = new Uint8Array(await (await fetch('fonturi/' + fisier + '.ttf')).arrayBuffer());
    let s = '';
    for (const b of octeti) s += String.fromCharCode(b);
    continut[f] = btoa(s);
  })).then(() => { masura = cuFonturi(new jsPDF({ unit: 'pt' })); gata(''); }, e => gata(String(e)));
}

const are = {};
function areSemn(font, semn) {
  const cheie = font + semn;
  if (!(cheie in are)) {
    masura.setFont(font);
    are[cheie] = masura.getFont().metadata.characterToGlyph(semn.codePointAt(0)) > 0;
  }
  return are[cheie];
}

// Împarte textul pe bucăți după fontul care conține semnele; emoji-urile, care nu există în fonturi, se omit
function bucati(text, bold) {
  const baza = bold ? 'bold' : 'regular';
  const r = [];
  for (const semn of text) {
    const font = semn.codePointAt(0) > 0xffff ? null : areSemn(baza, semn) ? baza : areSemn('simboluri', semn) ? 'simboluri' : null;
    if (!font) continue;
    const ultima = r[r.length - 1];
    if (ultima && ultima.font === font) ultima.text += semn; else r.push({ font, text: semn });
  }
  if (r.length && r[0].text.startsWith(' ') && !text.startsWith(' ')) r[0].text = r[0].text.trimStart();
  return r;
}

function latime(doc, parti, marime) {
  doc.setFontSize(marime);
  return parti.reduce((t, b) => { doc.setFont(b.font); return t + doc.getTextWidth(b.text); }, 0);
}

export function latimeText(text, marime, bold) { return masura ? latime(masura, bucati(text, bold), marime) : text.length * marime * 0.5; }

export function creeazaPdf(json) {
  const pagini = JSON.parse(json);
  const format = p => [p.latime, p.inaltime];
  const orientare = p => p.latime > p.inaltime ? 'landscape' : 'portrait';
  const doc = cuFonturi(new jsPDF({ unit: 'pt', format: format(pagini[0]), orientation: orientare(pagini[0]), compress: true }));
  pagini.forEach((p, i) => {
    if (i) doc.addPage(format(p), orientare(p));
    for (const c of p.comenzi) {
      const mod = c.contur ? 'S' : 'F';
      if (c.contur) { doc.setDrawColor(c.culoare); doc.setLineWidth(c.grosime); } else { doc.setFillColor(c.culoare); doc.setTextColor(c.culoare); }
      const [a, b, x2, y2] = c.n;
      if (c.tip === 'text') {
        const parti = bucati(c.text, c.bold);
        const total = latime(doc, parti, c.marime);
        let x = a - (c.aliniere === 'RIGHT' ? total : c.aliniere === 'CENTER' ? total / 2 : 0);
        for (const parte of parti) {
          doc.setFont(parte.font);
          doc.text(parte.text, x, b);
          x += doc.getTextWidth(parte.text);
        }
      } else if (c.tip === 'dreptunghi') {
        if (c.raza) doc.roundedRect(a, b, x2 - a, y2 - b, c.raza, c.raza, mod); else doc.rect(a, b, x2 - a, y2 - b, mod);
      } else if (c.tip === 'linie') {
        doc.line(a, b, x2, y2);
      } else {
        let k = 0;
        for (const pas of c.pasi) {
          if (pas === 'M') { doc.moveTo(c.n[k], c.n[k + 1]); k += 2; }
          else if (pas === 'L') { doc.lineTo(c.n[k], c.n[k + 1]); k += 2; }
          else if (pas === 'C') { doc.curveTo(...c.n.slice(k, k + 6)); k += 6; }
          else doc.close();
        }
        if (c.contur) doc.stroke(); else doc.fill();
      }
    }
  });
  return doc.output('datauristring').split(',').pop();
}

export function deschideFisier(nume, tip, base64, distribuie) {
  const octeti = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
  const fisier = new File([octeti], nume, { type: tip });
  const url = URL.createObjectURL(fisier);
  setTimeout(() => URL.revokeObjectURL(url), 600000);
  const descarca = () => {
    const a = document.createElement('a');
    a.href = url; a.download = nume;
    document.body.appendChild(a); a.click(); a.remove();
  };
  // Pe telefon se deschide lista de aplicații (WhatsApp etc.); pe calculator fișierul se descarcă
  if (distribuie && matchMedia('(pointer: coarse)').matches && navigator.canShare?.({ files: [fisier] })) {
    navigator.share({ files: [fisier], title: nume }).catch(e => { if (e.name !== 'AbortError') descarca(); });
  } else if (distribuie || !window.open(url, '_blank')) descarca();
}

export function alegeFisier(tipuri, gata) {
  const camp = document.createElement('input');
  camp.type = 'file'; camp.accept = tipuri;
  camp.onchange = () => {
    if (!camp.files.length) return;
    const cititor = new FileReader();
    cititor.onload = () => gata(cititor.result.split(',').pop());
    cititor.readAsDataURL(camp.files[0]);
  };
  camp.click();
}

export function citesteFont(nume, gata) {
  fetch('fonturi/' + nume + '.ttf').then(r => r.arrayBuffer()).then(b => {
    let s = '';
    for (const x of new Uint8Array(b)) s += String.fromCharCode(x);
    gata(btoa(s));
  }, () => gata(''));
}
