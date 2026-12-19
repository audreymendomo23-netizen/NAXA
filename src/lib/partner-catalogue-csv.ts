import { isMedicationProduct } from "@/lib/universe-product-rules";

function parseSemicolonCsv(source: string): string[][] {
  const rows: string[][] = [];
  let row: string[] = [], cell = "", quoted = false;
  for (let i = 0; i < source.length; i++) {
    const ch = source[i];
    if (quoted && ch === '"' && source[i + 1] === '"') { cell += '"'; i++; }
    else if (ch === '"') quoted = !quoted;
    else if (ch === ";" && !quoted) { row.push(cell.trim()); cell = ""; }
    else if ((ch === "\n" || ch === "\r") && !quoted) {
      if (ch === "\r" && source[i + 1] === "\n") i++;
      row.push(cell.trim()); cell = "";
      if (row.some((v) => v !== "")) rows.push(row);
      row = [];
    } else cell += ch;
  }
  if (quoted) throw new Error("CSV: guillemet non fermé");
  row.push(cell.trim());
  if (row.some((v) => v !== "")) rows.push(row);
  return rows;
}

export function parsePartnerCatalogueCsv(source:string,universe:"parapharmacie"|"bebe-maman") {
  let rows: string[][];
  try { rows = parseSemicolonCsv(source.replace(/^\uFEFF/, "")); }
  catch { return {error:"csv"} as const; }
  if (rows.length < 2 || rows.length > 501) return {error:"csv"} as const;
  const headers = rows[0].map((h) => h.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/\s+/g, "_"));
  const required = ["name", "price_fcfa", "stock_quantity"];
  if (new Set(headers).size !== headers.length || required.some((h) => !headers.includes(h))) return {error:"csv"} as const;
  const idx = (name: string) => headers.indexOf(name);
  const val = (row: string[], name: string) => idx(name) < 0 ? "" : String(row[idx(name)] ?? "").trim();
  const payload: Record<string, unknown>[] = [];
  for (const row of rows.slice(1)) {
    if (row.length !== headers.length) return {error:"csv"} as const;
    const name = val(row, "name");
    const priceRaw = val(row, "price_fcfa");
    const stockRaw = val(row, "stock_quantity");
    const price = Number(priceRaw);
    const stock = Number(stockRaw.replace(",", "."));
    const thresholdRaw = val(row, "low_stock_threshold");
    const threshold = thresholdRaw === "" ? 3 : Number(thresholdRaw.replace(",", "."));
    const expiresAt = val(row, "expires_at");
    const photo = val(row, "photo_url");
    const validDate = (value: string) => {
      if (!/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(value)) return false;
      const parsed = new Date(value + "T00:00:00.000Z");
      return !Number.isNaN(parsed.valueOf()) && parsed.toISOString().slice(0, 10) === value;
    };
    if (name.length < 2 || name.length > 180 || !priceRaw || !Number.isSafeInteger(price) || price < 0 ||
        !stockRaw || !Number.isFinite(stock) || stock < 0 || stock > 1000000 ||
        !Number.isFinite(threshold) || threshold < 0 || threshold > 1000000 ||
        (expiresAt !== "" && !validDate(expiresAt)) || (photo && !/^https:\/\//i.test(photo))) return {error:"csv"} as const;
    const brand = val(row, "brand").slice(0,120) || null;
    const category = val(row, "category").slice(0,100) || "Autres";
    const description = val(row, "description").slice(0,600) || null;
    if (universe === "parapharmacie" && isMedicationProduct({ name, brand, category, description })) {
      return {error:"produit"} as const;
    }
    payload.push({
      name, brand, category, description,
      photo_url: photo || null, price_fcfa: price, stock_quantity: stock,
      unit_label: val(row, "unit_label").slice(0,30) || "unité",
      expires_at: expiresAt || null,
      low_stock_threshold: threshold,
    });
  }
  if (!payload.length) return {error:"csv"} as const;
  return {payload} as const;
}
