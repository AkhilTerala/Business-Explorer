import { useLabels } from '../../locales/labels'

const en = {
  totals: 'Verified business and registered seeker totals cover all localities and opportunity types.',
  title: 'Admin dashboard', now: 'Marketplace now', pending: 'Awaiting review', month: 'Month (IST)',
  seekers: 'Registered seekers', verified: 'Verified businesses', live: 'Live listings', active: 'Businesses with live listings',
  confirmed: 'Confirmed outcomes', hint: 'Counted when both parties confirm, using India time.',
  applications: 'Applications', unanswered: 'Unanswered', response: 'Median first response', minutes: 'min',
  matched: '30-day match rate', waiting: 'Still observing', empty: 'No applications in this period.',
  note: 'Applications are grouped by submission month. Match rate appears 30 days after the month ends.',
  sample: 'Local demo · Fictional activity', refresh: 'Refresh dashboard', scope: 'Listing activity',
  breakdown: 'Outcomes by opportunity type', global: 'Across all localities and opportunity types',
}
const te: typeof en = {
  totals: 'ధృవీకరించిన వ్యాపారాలు, నమోదైన అభ్యర్థుల సంఖ్యలో అన్ని ప్రాంతాలు, అన్ని రకాల అవకాశాలు ఉంటాయి.',
  title: 'అడ్మిన్ డాష్‌బోర్డ్', now: 'ప్రస్తుత మార్కెట్', pending: 'సమీక్ష కోసం', month: 'నెల (భారత కాలమానం)',
  seekers: 'నమోదైన అభ్యర్థులు', verified: 'ధృవీకరించిన వ్యాపారాలు', live: 'ప్రస్తుత అవకాశాలు', active: 'అవకాశాలున్న వ్యాపారాలు',
  confirmed: 'ధృవీకరించిన ఫలితాలు', hint: 'ఇద్దరూ నిర్ధారించిన తేదీని భారత కాలమానం ప్రకారం లెక్కిస్తాం.',
  applications: 'దరఖాస్తులు', unanswered: 'స్పందన రానివి', response: 'తొలి స్పందన సమయం (మధ్యగతం)', minutes: 'నిమి.',
  matched: '30 రోజుల్లో ఫలితాల శాతం', waiting: 'పరిశీలనలో ఉంది', empty: 'ఈ కాలంలో దరఖాస్తులు లేవు.',
  note: 'దరఖాస్తు చేసిన నెల ఆధారంగా లెక్కిస్తాం. నెల ముగిసిన 30 రోజుల తర్వాత ఫలితాల శాతం కనిపిస్తుంది.',
  sample: 'స్థానిక డెమో · నమూనా సమాచారం', refresh: 'మళ్లీ లోడ్ చేయండి', scope: 'అవకాశాల వివరాలు',
  breakdown: 'రకం వారీగా ఫలితాలు', global: 'అన్ని ప్రాంతాలు, అన్ని రకాల అవకాశాలు',
}
export function useAdminCopy() { return useLabels().lang === 'en' ? en : te }
