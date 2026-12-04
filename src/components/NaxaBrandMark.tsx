/** NAXA+ visual identity, independent of routing and authorization. */
export function NaxaBrandMark({ clair = false, taille = 40, animate = true, compact = false }: { clair?: boolean; taille?: number; animate?: boolean; compact?: boolean }) {
  return <svg data-naxa-brand role="img" aria-label="NAXA+" viewBox={compact ? "322 7 80 80" : "0 0 406 100"} width={compact ? taille : Math.round(taille*4.06)} height={taille} className={`naxa-brand-mark ${clair?"naxa-brand-light":"naxa-brand-dark"} ${animate?"naxa-brand-motion":""}`} style={{flexShrink:0,maxWidth:"100%",height:"auto"}}>
    <title>NAXA+</title>
    <path visibility={compact ? "hidden" : undefined} className="naxa-brand-word" d="M10 18H27L63 65V18H81V82H64L28 35V82H10Z M90 82L116 18H135L161 82H141L125 39L110 82Z M109 57H141L148 72H102Z M170 18H192L208 40L225 18H247L219 49L249 82H226L208 60L190 82H168L197 49Z M255 82L281 18H300L326 82H306L290 39L275 82Z M274 57H306L313 72H267Z"/>
    <path className="naxa-brand-plus" d="M352 13H372V37H396V57H372V81H352V57H328V37H352Z"/>
  </svg>;
}
