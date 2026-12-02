// Shared civil date and source-completeness rules for NAXA Cameroon ERP.
export function validAccountingDate(value: string | null | undefined): string | null {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return null;
  const parsed = new Date(value + "T00:00:00Z");
  return Number.isFinite(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value ? value : null;
}
export function accountingPeriod(start: string | null | undefined, end: string | null | undefined) {
  const debut = validAccountingDate(start), fin = validAccountingDate(end);
  const invalid = Boolean((start && !debut) || (end && !fin) || (debut && fin && debut > fin));
  return { debut, fin, invalid,
    from: debut ? new Date(debut + "T00:00:00+01:00").toISOString() : null,
    until: fin ? new Date(Date.parse(fin + "T00:00:00+01:00") + 86400000).toISOString() : null };
}
export function accountingSourceIncomplete(count: number | null | undefined, loaded: number): boolean {
  return typeof count !== "number" || !Number.isSafeInteger(count) || count !== loaded;
}
