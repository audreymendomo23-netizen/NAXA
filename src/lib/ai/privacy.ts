/** Redaction of obvious identifiers, not a guarantee of anonymisation. */
export function redactExternalText(value:string):string {
  return value.replace(/[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}/g,"[masqué]")
    .replace(/(?:\+?\d[\s().-]*){7,}/g,"[masqué]")
    .replace(/\b(?:nom|pr[ée]nom|patient|adresse|matricule|identifiant)\s*[:=]\s*[^,;\n]+/gi,"[masqué]").trim();
}
export function stockCellShape(value:unknown):string {
  if(value==null||String(value).trim()==="")return "vide";
  const s=String(value).trim();
  if(/^\d{4}-\d{2}-\d{2}$|^\d{1,2}[/-]\d{1,2}[/-]\d{2,4}$/.test(s))return "date";
  return /^[+-]?\d[\d\s.,]*$/.test(s)?"nombre":"texte";
}
