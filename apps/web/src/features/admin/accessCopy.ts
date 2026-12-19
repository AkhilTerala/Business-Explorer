import { useLabels } from '../../locales/labels'

const en = {
  directory: 'User accounts', audit: 'Decision history', status: 'Account status', id: 'Account ID', joined: 'Joined',
  reviewer: 'Reviewer', subject: 'Subject', reference: 'Audit reference', clear: 'Clear search', reason: 'Reason',
  ACTIVE: 'Active', SUSPENDED: 'Suspended', empty: 'No matching accounts.', none: 'No decisions recorded.',
  confirm: 'I checked the account ID and the reason for this action.',
  suspend: 'Suspend account', restore: 'Restore access', saved: 'Account status updated',
  scope: 'This directory excludes staff. Find an exact account ID on My profile.',
  warning: 'This signs the user out on all devices. Their businesses and listings keep their own status.',
  restoreHint: 'The user will need a new sign-in code. Previous sessions stay signed out.',
  SPAM: 'Spam', FRAUD: 'Fraud', HARASSMENT: 'Harassment', REVIEW_CLEARED: 'Cleared after review',
  ACCOUNT_SUSPENDED: 'Account suspended', ACCOUNT_RESTORED: 'Access restored',
  REQUEST_DECIDED: 'Verification reviewed', LISTING_REVIEWED: 'Listing reviewed',
  BUSINESS_SUSPENDED: 'Business suspended', MODERATOR_CLOSED: 'Listing closed',
  REPORT_DISMISSED: 'Report dismissed', REPORT_SUBSTANTIATED: 'Report substantiated',
  PENDING: 'Pending', APPROVED: 'Approved', REJECTED: 'Rejected', PUBLISHED: 'Published', VERIFIED: 'Verified',
  OPEN: 'Open', RESOLVED: 'Resolved', CLOSED: 'Closed', DRAFT: 'Draft',
}
const te: typeof en = {
  directory: 'వినియోగదారుల ఖాతాలు', audit: 'నిర్ణయాల చరిత్ర', status: 'ఖాతా స్థితి', id: 'ఖాతా ఐడీ', joined: 'చేరిన తేదీ',
  reviewer: 'సమీక్షకులు', subject: 'విషయం', reference: 'ఆడిట్ సూచిక', clear: 'వెతుకులాట తొలగించండి', reason: 'కారణం',
  ACTIVE: 'క్రియాశీలం', SUSPENDED: 'నిలిపివేశారు', empty: 'సరిపోలే ఖాతాలు లేవు.', none: 'నిర్ణయాలు లేవు.',
  confirm: 'ఖాతా ఐడీ, చర్యకు కారణం పరిశీలించాను.',
  suspend: 'ఖాతా నిలిపివేయండి', restore: 'ప్రవేశం పునరుద్ధరించండి', saved: 'ఖాతా స్థితి మారింది',
  scope: 'సిబ్బంది ఖాతాలు ఇక్కడ కనిపించవు. నా ప్రొఫైల్‌లో ఖాతా ఐడీ చూడండి.',
  warning: 'అన్ని పరికరాల్లో సైన్ అవుట్ అవుతారు. వ్యాపారాలు, అవకాశాల స్థితి మారదు.',
  restoreHint: 'సైన్ ఇన్ చేయడానికి కొత్త కోడ్ అవసరం. పాత సెషన్లు పనిచేయవు.',
  SPAM: 'స్పామ్', FRAUD: 'మోసం', HARASSMENT: 'వేధింపులు', REVIEW_CLEARED: 'సమీక్ష తర్వాత అనుమతి',
  ACCOUNT_SUSPENDED: 'ఖాతా నిలిపివేశారు', ACCOUNT_RESTORED: 'ప్రవేశం పునరుద్ధరించారు',
  REQUEST_DECIDED: 'ధృవీకరణ సమీక్షించారు', LISTING_REVIEWED: 'అవకాశం సమీక్షించారు',
  BUSINESS_SUSPENDED: 'వ్యాపారం నిలిపివేశారు', MODERATOR_CLOSED: 'అవకాశం మూసివేశారు',
  REPORT_DISMISSED: 'ఫిర్యాదు తిరస్కరించారు', REPORT_SUBSTANTIATED: 'ఫిర్యాదుకు ఆధారం ఉంది',
  PENDING: 'పెండింగ్', APPROVED: 'ఆమోదించారు', REJECTED: 'తిరస్కరించారు', PUBLISHED: 'ప్రచురించారు', VERIFIED: 'ధృవీకరించారు',
  OPEN: 'పరిశీలనలో ఉంది', RESOLVED: 'పరిష్కరించారు', CLOSED: 'మూసివేశారు', DRAFT: 'ముసాయిదా',
}
export function useAccessCopy() { return useLabels().lang === 'te' ? te : en }
