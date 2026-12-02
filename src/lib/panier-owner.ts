// Canonical owner identity used before grouping, checkout and exact removal.
export type CartOwnerFields = { owner_type?: "pharmacie" | "parapharmacie"; owner_id?: string; pharmacie_id?: string; partner_id?: string };
export function cartOwner(line: CartOwnerFields) {
 const type=line.owner_type??(line.pharmacie_id?"pharmacie":line.partner_id?"parapharmacie":undefined);
 const legacy=type==="pharmacie"?line.pharmacie_id:type==="parapharmacie"?line.partner_id:undefined;
 const conflicting=Boolean((line.owner_id&&legacy&&line.owner_id!==legacy)||(line.pharmacie_id&&line.partner_id)||(type==="pharmacie"&&line.partner_id)||(type==="parapharmacie"&&line.pharmacie_id));
 return {type,id:conflicting?undefined:line.owner_id??legacy,conflicting};
}
export function belongsToPharmacy(line: CartOwnerFields, pharmacy: string): boolean {
 const o=cartOwner(line);return Boolean(pharmacy&&o.type==="pharmacie"&&o.id===pharmacy&&!o.conflicting);
}
