import { createContext, useContext } from 'react'
import type { Language, Locality, Money } from '../api/client'

const en = {
  saved: 'Saved opportunities', save: 'Save opportunity', unsave: 'Remove from saved', loginSave: 'Sign in to save',
  noSaved: 'No saved opportunities yet. Open a listing to save it here.', gone: 'This opportunity is no longer available.',
  backSaved: 'Back to saved opportunities', savedIntro: 'Keep track of opportunities you want to revisit. Availability is checked when you load this page.',
  savedAvailability: 'Availability', allSaved: 'All saved', availableSaved: 'Available', unavailableSaved: 'Unavailable',
  refreshSaved: 'Refresh saved', savedMatches: 'Matching saved opportunities', savedOn: 'Saved on', savedRemoved: 'Opportunity removed from saved.',
  noSavedMatches: 'No saved opportunities match these filters.', savedPageEmpty: 'No saved opportunities remain on this page. Return to the first page or clear the filters.',
  hiddenSavedHint: 'Unavailable listings have no category details. Choose All saved or Available to filter by type.', savedPages: 'Saved opportunity pages',
  skip: 'Skip to main content', samples: 'Sample listings', language: 'Language', city: 'Hyderabad',
  heading: 'Find opportunities', nearby: 'near you', subtitle: 'Explore local jobs, partnerships and franchises in Hyderabad.',
  search: 'Search', placeholder: 'Role, skill or business', location: 'Locality', allAreas: 'All localities',
  types: 'Opportunity type', all: 'All opportunities', JOB: 'Jobs', PARTNERSHIP: 'Partnerships', FRANCHISE: 'Franchises',
  job: 'Job', partnership: 'Partnership', franchise: 'Franchise', filters: 'Filters', apply: 'Apply filters',
  reset: 'Clear filters', any: 'Any', employment: 'Employment type', period: 'Pay period',
  min: 'Minimum (₹)', max: 'Maximum (₹)', pay: 'Pay', capital: 'Capital required', investment: 'Investment',
  lower: 'Maximum must be at least the minimum.', choosePeriod: 'Choose a pay period to compare wages.',
  FULL_TIME: 'Full-time', PART_TIME: 'Part-time', DAILY_WAGE: 'Daily wage',
  MONTH: 'month', DAY: 'day', WEEK: 'week', HOUR: 'hour', free: 'No capital required',
  removeFilter: 'Remove filter', areas: 'localities', chooseAreas: 'Search in',
  sortBy: 'Sort results', bestMatch: 'Best match',
  newest: 'Newest first', latest: 'Latest opportunities', results: 'Search results', more: 'Load more',
  details: 'View details', loading: 'Loading…', notFound: 'This page is unavailable.',
  failed: 'Couldn’t load this information. Check your connection and try again.',
  invalid: 'These filters are invalid. Clear them and try again.', expired: 'This search has expired. Restart your search.',
  empty: 'No opportunities found', emptyHint: 'Try another keyword or change the locality.',
  retry: 'Try again', back: 'Back to explore', close: 'Close', posted: 'Posted', closes: 'Closes',
  hours: 'Working hours', skills: 'Skills', work: 'Working role', ownership: 'Proposed ownership',
  profits: 'Proposed profit share', authorization: 'Authorization summary', about: 'About the opportunity',
  profile: 'View business profile', listings: 'Active opportunities', noListings: 'No active opportunities',
  backBusiness: 'Back to business', businessTypes: 'Opportunities at this business',
  businessJobs: 'Full-time, part-time and daily-wage work. Compare pay and working hours.',
  businessPartnerships: 'Working roles in a business. Review capital, ownership and profit-sharing terms.',
  businessFranchises: 'Franchise opportunities. Review the investment and authorization details.',
  noBusinessJobs: 'This business has no active jobs.', noBusinessPartnerships: 'This business has no active partnerships.',
  noBusinessFranchises: 'This business has no active franchises.',
  browseJobs: 'Explore jobs nearby', browsePartnerships: 'Explore partnerships nearby', browseFranchises: 'Explore franchises nearby',
  original: 'Listing language', sample: 'Sample business', verified: 'Verified business',
  simulated: 'Fictional business and terms for demonstration. Verification is simulated.',
  trust: 'EB reviewed business evidence. Placement and financial outcomes are never guaranteed.',
  intro: 'EB facilitates introductions only. Review the terms independently before investing.',
  safety: 'Applying for work is free. Never pay a candidate deposit.',
}
const te: typeof en = {
  saved: 'సేవ్ చేసిన అవకాశాలు', save: 'అవకాశాన్ని సేవ్ చేయండి', unsave: 'సేవ్ చేసిన వాటి నుంచి తీసేయండి', loginSave: 'సేవ్ చేయడానికి లాగిన్ అవ్వండి',
  noSaved: 'ఇంకా ఏ అవకాశాన్ని సేవ్ చేయలేదు. సేవ్ చేయడానికి ప్రకటనను తెరవండి.', gone: 'ఈ అవకాశం ఇప్పుడు అందుబాటులో లేదు.',
  backSaved: 'సేవ్ చేసిన అవకాశాలకు తిరిగి వెళ్లండి', savedIntro: 'మళ్లీ చూడాలనుకున్న అవకాశాలను ఇక్కడ ఉంచండి. పేజీ లోడ్ అయినప్పుడు అందుబాటును తనిఖీ చేస్తాం.',
  savedAvailability: 'అందుబాటు', allSaved: 'సేవ్ చేసినవన్నీ', availableSaved: 'అందుబాటులో ఉన్నాయి', unavailableSaved: 'అందుబాటులో లేవు',
  refreshSaved: 'సేవ్ చేసినవి మళ్లీ లోడ్ చేయండి', savedMatches: 'సరిపోలిన సేవ్ చేసిన అవకాశాలు', savedOn: 'సేవ్ చేసిన తేదీ', savedRemoved: 'సేవ్ చేసిన వాటి నుంచి అవకాశం తొలగించాం.',
  noSavedMatches: 'ఈ ఫిల్టర్లకు సరిపడే సేవ్ చేసిన అవకాశాలు లేవు.', savedPageEmpty: 'ఈ పేజీలో సేవ్ చేసిన అవకాశాలు లేవు. మొదటి పేజీకి వెళ్లండి లేదా ఫిల్టర్లు తొలగించండి.',
  hiddenSavedHint: 'అందుబాటులో లేని ప్రకటనల రకం వివరాలు కనిపించవు. రకం ఎంచుకోవడానికి సేవ్ చేసినవన్నీ లేదా అందుబాటులో ఉన్నవి ఎంచుకోండి.', savedPages: 'సేవ్ చేసిన అవకాశాల పేజీలు',
  skip: 'ప్రధాన విషయానికి వెళ్లండి', samples: 'నమూనా ప్రకటనలు', language: 'భాష', city: 'హైదరాబాద్',
  heading: 'అవకాశాలు వెతకండి', nearby: 'మీ దగ్గరే', subtitle: 'హైదరాబాద్‌లో ఉద్యోగాలు, భాగస్వామ్యాలు, ఫ్రాంచైజీలు చూడండి.',
  search: 'వెతకండి', placeholder: 'పని, నైపుణ్యం లేదా వ్యాపారం', location: 'ప్రాంతం', allAreas: 'అన్ని ప్రాంతాలు',
  types: 'అవకాశం రకం', all: 'అన్ని అవకాశాలు', JOB: 'ఉద్యోగాలు', PARTNERSHIP: 'భాగస్వామ్యాలు', FRANCHISE: 'ఫ్రాంచైజీలు',
  job: 'ఉద్యోగం', partnership: 'భాగస్వామ్యం', franchise: 'ఫ్రాంచైజీ', filters: 'ఫిల్టర్లు', apply: 'వర్తింపజేయండి',
  reset: 'ఫిల్టర్లు తొలగించండి', any: 'ఏదైనా', employment: 'ఉద్యోగ రకం', period: 'జీతం వ్యవధి',
  min: 'కనిష్ఠం (₹)', max: 'గరిష్ఠం (₹)', pay: 'జీతం', capital: 'అవసరమైన మూలధనం', investment: 'పెట్టుబడి',
  lower: 'గరిష్ఠం కనిష్ఠం కంటే తక్కువగా ఉండకూడదు.', choosePeriod: 'జీతాలు పోల్చడానికి వ్యవధి ఎంచుకోండి.',
  FULL_TIME: 'పూర్తి సమయం', PART_TIME: 'పార్ట్ టైమ్', DAILY_WAGE: 'రోజువారీ కూలి',
  MONTH: 'నెల', DAY: 'రోజు', WEEK: 'వారం', HOUR: 'గంట', free: 'మూలధనం అవసరం లేదు',
  removeFilter: 'ఫిల్టర్ తొలగించండి', areas: 'ప్రాంతాలు', chooseAreas: 'ప్రాంతాలు ఎంచుకోండి',
  sortBy: 'ఫలితాల క్రమం', bestMatch: 'బాగా సరిపోలేవి',
  newest: 'కొత్తవి ముందు', latest: 'తాజా అవకాశాలు', results: 'శోధన ఫలితాలు', more: 'మరిన్ని చూడండి',
  details: 'వివరాలు', loading: 'లోడ్ అవుతోంది…', notFound: 'ఈ పేజీ అందుబాటులో లేదు.',
  failed: 'సమాచారం రాలేదు. కనెక్షన్ చూసి మళ్లీ ప్రయత్నించండి.',
  invalid: 'ఫిల్టర్లు తొలగించి మళ్లీ ప్రయత్నించండి.', expired: 'మళ్లీ వెతకండి.',
  empty: 'అవకాశాలు లేవు', emptyHint: 'వేరే పదం లేదా ప్రాంతం ప్రయత్నించండి.',
  retry: 'మళ్లీ ప్రయత్నించండి', back: 'అవకాశాలకు తిరిగి వెళ్లండి', close: 'మూసివేయండి', posted: 'ప్రచురణ', closes: 'చివరి తేదీ',
  hours: 'పని గంటలు', skills: 'నైపుణ్యాలు', work: 'పని బాధ్యతలు', ownership: 'ప్రతిపాదిత వాటా',
  profits: 'ప్రతిపాదిత లాభాల వాటా', authorization: 'అనుమతి వివరాలు', about: 'అవకాశం గురించి',
  profile: 'వ్యాపార వివరాలు', listings: 'ప్రస్తుత అవకాశాలు', noListings: 'ప్రస్తుత అవకాశాలు లేవు',
  backBusiness: 'వ్యాపార వివరాలకు తిరిగి వెళ్లండి', businessTypes: 'ఈ వ్యాపారంలో అవకాశాలు',
  businessJobs: 'పూర్తి సమయం, పార్ట్ టైమ్, రోజువారీ కూలి పనులు. జీతం, పని గంటలను పోల్చండి.',
  businessPartnerships: 'వ్యాపారంలో పని బాధ్యతలు. మూలధనం, యాజమాన్య వాటా, లాభాల పంపకం నిబంధనలను పరిశీలించండి.',
  businessFranchises: 'ఫ్రాంచైజీ అవకాశాలు. పెట్టుబడి, అనుమతి వివరాలను పరిశీలించండి.',
  noBusinessJobs: 'ఈ వ్యాపారంలో ప్రస్తుతం ఉద్యోగాలు లేవు.', noBusinessPartnerships: 'ఈ వ్యాపారంలో ప్రస్తుతం భాగస్వామ్య అవకాశాలు లేవు.',
  noBusinessFranchises: 'ఈ వ్యాపారంలో ప్రస్తుతం ఫ్రాంచైజీ అవకాశాలు లేవు.',
  browseJobs: 'దగ్గర్లో ఉద్యోగాలు చూడండి', browsePartnerships: 'దగ్గర్లో భాగస్వామ్య అవకాశాలు చూడండి', browseFranchises: 'దగ్గర్లో ఫ్రాంచైజీలు చూడండి',
  original: 'ప్రకటన భాష', sample: 'నమూనా వ్యాపారం', verified: 'ధృవీకరించిన వ్యాపారం',
  simulated: 'ఇది కల్పిత వ్యాపారం. వివరాలు, ధృవీకరణ నమూనా కోసం మాత్రమే.',
  trust: 'వ్యాపార ఆధారాలు పరిశీలించాం. ఉద్యోగం లేదా లాభాలకు హామీ లేదు.',
  intro: 'ఈబీ పరిచయం మాత్రమే చేస్తుంది. పెట్టుబడి పెట్టే ముందు నిబంధనలు పరిశీలించండి.',
  safety: 'దరఖాస్తు ఉచితం. డిపాజిట్ చెల్లించవద్దు.',
}

export const Locale = createContext<Language>('en')
export function useLabels() {
  const lang = useContext(Locale)
  const t = lang === 'te' ? te : en
  const locale = lang + '-IN'
  const currency = new Intl.NumberFormat(locale, { style: 'currency', currency: 'INR', minimumFractionDigits: 0 })
  return {
    lang, t,
    area: (l: Locality) => lang === 'te' ? l.nameTe : l.nameEn,
    range: (m: Money) => currency.format(m.minPaise / 100) +
      (m.minPaise === m.maxPaise ? '' : ' – ' + currency.format(m.maxPaise / 100)),
    date: (value: string) => new Date(value).toLocaleDateString(locale, { dateStyle: 'medium', timeZone: 'Asia/Kolkata' }),
    age: (value: string) => {
      const hours = Math.max(0, Math.floor((Date.now() - Date.parse(value)) / 3600000))
      return new Intl.RelativeTimeFormat(locale, { numeric: 'auto', style: 'short' })
        .format(hours < 24 ? -hours : -Math.floor(hours / 24), hours < 24 ? 'hour' : 'day')
    },
  }
}
