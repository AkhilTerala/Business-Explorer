import { useLabels } from '../../locales/labels'

const en = {
  mine: 'My reports', queue: 'Reports', title: 'Review report', report: 'Report a concern', signIn: 'Sign in to report',
  choose: 'Choose a reason', description: 'What happened? (optional)', send: 'Send report', sent: 'Report received',
  privacy: 'Only independent reviewers can see your explanation. Leave out personal information. Use fictional examples here.',
  duplicate: 'You already have an open report for this item.', uncertain: 'Check My reports before trying again.',
  DEPOSIT: 'Deposit requested', MISLEADING: 'Misleading terms', ABUSE: 'Abuse or harassment', OTHER: 'Other concern',
  OPEN: 'Open', RESOLVED: 'Resolved', status: 'Report status', empty: 'No reports here.', prior: 'Previous decisions on this item',
  DISMISSED: 'Not substantiated', SUBSTANTIATED: 'Substantiated', verdict: 'Finding', reason: 'Private decision notes',
  action: 'Enforcement', NONE: 'No further action', CLOSE_LISTING: 'Close listing', SUSPEND_BUSINESS: 'Suspend business',
  suspend: 'All listings for this business will be hidden. New applications and contact access will stop.',
  confirm: 'I reviewed the target and understand the effect of this decision.', submit: 'Resolve report',
  audit: 'Audit reference', age: 'Oldest open report (hours)', filed: 'Reports filed', upheld: 'Substantiated',
  rate: 'Reports per 100 live listings', trust: 'Trust and safety', tip: 'Keep the report and reporter private when writing to the owner.',
}
const te: typeof en = {
  mine: 'నా ఫిర్యాదులు', queue: 'ఫిర్యాదులు', title: 'ఫిర్యాదు సమీక్ష', report: 'ఫిర్యాదు చేయండి', signIn: 'ఫిర్యాదు చేయడానికి సైన్ ఇన్ చేయండి',
  choose: 'కారణం ఎంచుకోండి', description: 'ఏం జరిగింది? (ఐచ్ఛికం)', send: 'ఫిర్యాదు పంపండి', sent: 'ఫిర్యాదు అందింది',
  privacy: 'స్వతంత్ర సమీక్షకులు మాత్రమే మీ వివరణ చదవగలరు. వ్యక్తిగత వివరాలు ఇవ్వకండి. నమూనాలను మాత్రమే వాడండి.',
  duplicate: 'దీనిపై మీ ఫిర్యాదు ఇప్పటికే పరిశీలనలో ఉంది.', uncertain: 'మళ్లీ ప్రయత్నించే ముందు నా ఫిర్యాదులు చూడండి.',
  DEPOSIT: 'డిపాజిట్ అడిగారు', MISLEADING: 'తప్పుదారి పట్టించే నిబంధనలు', ABUSE: 'వేధింపులు', OTHER: 'ఇతర కారణం',
  OPEN: 'పరిశీలనలో ఉంది', RESOLVED: 'పరిష్కరించబడింది', status: 'ఫిర్యాదు స్థితి', empty: 'ఫిర్యాదులు లేవు.', prior: 'గత నిర్ణయాలు',
  DISMISSED: 'ఆధారం లేదు', SUBSTANTIATED: 'ఆధారం ఉంది', verdict: 'నిర్ణయం', reason: 'సమీక్షకుల కోసం గమనికలు',
  action: 'చర్య', NONE: 'తదుపరి చర్య లేదు', CLOSE_LISTING: 'అవకాశాన్ని మూసివేయండి', SUSPEND_BUSINESS: 'వ్యాపారాన్ని నిలిపివేయండి',
  suspend: 'ఈ వ్యాపార అవకాశాలన్నీ కనిపించవు. కొత్త దరఖాస్తులు, ఫోన్ నంబర్ చూడటం ఆగిపోతాయి.',
  confirm: 'వివరాలు పరిశీలించాను. ఈ నిర్ణయం ప్రభావం అర్థమైంది.', submit: 'ఫిర్యాదును పరిష్కరించండి',
  audit: 'ఆడిట్ సూచిక', age: 'పాత ఫిర్యాదు వయస్సు (గంటలు)', filed: 'వచ్చిన ఫిర్యాదులు', upheld: 'ఆధారమున్నవి',
  rate: 'ప్రతి 100 అవకాశాలకు ఫిర్యాదులు', trust: 'నమ్మకం, భద్రత', tip: 'యజమానికి ఫిర్యాదు లేదా ఫిర్యాదుదారు వివరాలు తెలపకండి.',
}
export function useReportCopy() { return useLabels().lang === 'te' ? te : en }
