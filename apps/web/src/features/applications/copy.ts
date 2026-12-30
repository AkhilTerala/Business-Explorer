import { useLabels } from '../../locales/labels'

const en = {
  notifications: 'Notifications', allUpdates: 'All updates',
  unreadLabel: 'unread', unreadOnly: 'Unread only', updateFilter: 'Show updates', markAll: 'Mark all as read',
  allRead: 'Updates marked as read.', noUnread: 'You’re all caught up. No unread updates.',
  countUnavailable: 'The unread count is unavailable. Refresh to check again.',
  readFailed: 'We couldn’t confirm the change. Refresh to check the latest updates.',
  detailsListing: 'Manage opportunity', mine: 'My applications', updates: 'Application updates', queue: 'View applicants', inbox: 'Applicants',
  apply: 'Apply for job', express: 'Express interest', guest: 'Sign in to apply', guestInterest: 'Sign in to express interest',
  track: 'Track application', review: 'Review before sending', confirm: 'Confirm and send', cancel: 'Cancel',
  shared: 'The business receives only the display name and skills shown below. Your phone and budget stay private.',
  name: 'Display name', none: 'Not provided', edit: 'Edit profile', own: 'This is your business. You can review applicants here.',
  interrupted: 'The response was interrupted. Review the latest record below before making another change.',
  stale: 'This application changed elsewhere. Review the latest details below.',
  unknown: 'We couldn’t check the result. Reconnect and try again to reload the application. Your change won’t be resent.',
  pending: 'We couldn’t confirm submission. Check your application before trying again.', check: 'Check submission',
  lost: 'This listing is no longer accepting applications.', changed: 'Your profile changed. Review it again before sending.',
  filter: 'Application status', all: 'All statuses', empty: 'No applications to show.', noUpdates: 'No updates yet.',
  SUBMITTED: 'Submitted', SHORTLISTED: 'Shortlisted', ACCEPTED: 'Accepted', REJECTED: 'Rejected', WITHDRAWN: 'Withdrawn',
  shortlist: 'Shortlist', accept: 'Accept', reject: 'Reject', withdraw: 'Withdraw application',
  decide: 'Confirm decision', final: 'This decision is final. A second application cannot be sent.',
  history: 'Status history', sent: 'Application received', received: 'Interest received', refresh: 'Refresh status',
  verified: 'The business must be verified to make a decision.', read: 'Mark as read', unread: 'New',
  details: 'Application details', identity: 'Applicant',
}
const te: typeof en = {
  notifications: 'నోటిఫికేషన్లు', allUpdates: 'సమాచారం అంతా',
  unreadLabel: 'చదవనివి', unreadOnly: 'చదవనివి మాత్రమే', updateFilter: 'సమాచారం చూపించండి', markAll: 'అన్నీ చదివినట్లు గుర్తించండి',
  allRead: 'సమాచారాన్ని చదివినట్లు గుర్తించాము.', noUnread: 'చదవని సమాచారం లేదు.',
  countUnavailable: 'చదవని సమాచారం సంఖ్య అందుబాటులో లేదు. మళ్లీ తనిఖీ చేయండి.',
  readFailed: 'మార్పును నిర్ధారించలేకపోయాము. తాజా సమాచారాన్ని మళ్లీ చూడండి.',
  detailsListing: 'అవకాశాన్ని నిర్వహించండి', mine: 'నా దరఖాస్తులు', updates: 'దరఖాస్తు సమాచారం', queue: 'దరఖాస్తుదారులను చూడండి', inbox: 'దరఖాస్తుదారులు',
  apply: 'ఉద్యోగానికి దరఖాస్తు చేయండి', express: 'ఆసక్తి తెలియజేయండి', guest: 'దరఖాస్తు చేయడానికి లాగిన్ అవ్వండి',
  guestInterest: 'ఆసక్తి తెలియజేయడానికి లాగిన్ అవ్వండి', track: 'దరఖాస్తు స్థితి', review: 'పంపే ముందు సరిచూడండి',
  confirm: 'నిర్ధారించి పంపండి', cancel: 'రద్దు చేయండి', shared: 'వ్యాపారానికి కింద చూపిన పేరు, నైపుణ్యాలు మాత్రమే అందుతాయి. మీ ఫోన్, బడ్జెట్ గోప్యంగా ఉంటాయి.',
  name: 'కనిపించే పేరు', none: 'ఇవ్వలేదు', edit: 'ప్రొఫైల్ మార్చండి', own: 'ఇది మీ వ్యాపారం. ఇక్కడ దరఖాస్తులను పరిశీలించవచ్చు.',
  interrupted: 'స్పందన అందలేదు. మరో మార్పు చేసే ముందు కింద ఉన్న తాజా వివరాలను పరిశీలించండి.',
  stale: 'ఈ దరఖాస్తు వేరే చోట మారింది. కింద ఉన్న తాజా వివరాలను పరిశీలించండి.',
  unknown: 'ఫలితం తెలియలేదు. ఇంటర్నెట్‌కు కనెక్ట్ అయి దరఖాస్తును మళ్లీ చూడండి. మీ మార్పును మళ్లీ పంపము.',
  pending: 'దరఖాస్తు అందిందో తెలియలేదు. మళ్లీ పంపే ముందు స్థితిని చూడండి.', check: 'స్థితిని తనిఖీ చేయండి',
  lost: 'ఈ అవకాశం కోసం ఇప్పుడు దరఖాస్తు చేయలేరు.', changed: 'మీ ప్రొఫైల్ మారింది. పంపే ముందు మళ్లీ సరిచూడండి.',
  filter: 'దరఖాస్తు స్థితి', all: 'అన్ని స్థితులు', empty: 'దరఖాస్తులు లేవు.', noUpdates: 'కొత్త సమాచారం లేదు.',
  SUBMITTED: 'పంపారు', SHORTLISTED: 'తొలి ఎంపిక', ACCEPTED: 'ఆమోదించారు', REJECTED: 'తిరస్కరించారు', WITHDRAWN: 'వెనక్కి తీసుకున్నారు',
  shortlist: 'తొలి ఎంపిక చేయండి', accept: 'ఆమోదించండి', reject: 'తిరస్కరించండి', withdraw: 'దరఖాస్తు వెనక్కి తీసుకోండి',
  decide: 'నిర్ణయాన్ని నిర్ధారించండి', final: 'ఇది తుది నిర్ణయం. మళ్లీ దరఖాస్తు చేయలేరు.',
  history: 'స్థితి చరిత్ర', sent: 'దరఖాస్తు అందింది', received: 'మీ ఆసక్తి నమోదైంది', refresh: 'స్థితిని నవీకరించండి',
  verified: 'నిర్ణయానికి ముందు వ్యాపార ధృవీకరణ అవసరం.', read: 'చదివినట్లు గుర్తించండి', unread: 'కొత్తది',
  details: 'దరఖాస్తు వివరాలు', identity: 'దరఖాస్తుదారు',
}
export function useApplications() {
  const { lang } = useLabels()
  return lang === 'te' ? te : en
}
