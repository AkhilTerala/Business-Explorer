import { useLabels } from '../../locales/labels'

const en = {
  listings: 'Manage opportunities', create: 'New opportunity', edit: 'Edit draft', save: 'Save draft',
  empty: 'No opportunities yet. Start a draft for this business.', title: 'Opportunity title',
  note: 'Drafts are private. You can finish the terms later. Use fictional details and leave out contact information.',
  types: 'Select one category. It stays fixed once saved.', terms: 'Terms and requirements',
  range: 'Enter both amounts or leave both blank. For a fixed amount, enter it twice.',
  invalid: 'Check your entries. Use up to 20 skills of 50 characters each and a future closing date.',
  money: 'Enter a valid range with up to two decimal places. Job pay must be positive.',
  date: 'Closing date in India', deadline: 'Closes at the end of the selected day in India.',
  comma: 'Separate skills with commas.', saved: 'Draft saved', preview: 'Listing preview',
  DRAFT: 'Draft', PENDING: 'In review', PUBLISHED: 'Published', CLOSED: 'Closed', EXPIRED: 'Expired',
  missing: 'To complete', suspended: 'Management is paused while this business is suspended.',
}
const te: typeof en = {
  listings: 'అవకాశాల నిర్వహణ', create: 'కొత్త అవకాశం', edit: 'ముసాయిదా మార్చండి', save: 'ముసాయిదా సేవ్ చేయండి',
  empty: 'ఇంకా అవకాశాలు లేవు. ఈ వ్యాపారం కోసం ముసాయిదా ప్రారంభించండి.', title: 'అవకాశం శీర్షిక',
  note: 'ముసాయిదాలు ప్రైవేట్. నిబంధనలను తర్వాత పూర్తి చేయవచ్చు. కల్పిత వివరాలు మాత్రమే వాడండి. సంప్రదింపు వివరాలు ఇవ్వవద్దు.',
  types: 'ఒక రకాన్ని ఎంచుకోండి. సేవ్ చేసిన తర్వాత మార్చలేరు.', terms: 'నిబంధనలు, అర్హతలు',
  range: 'రెండు మొత్తాలు ఇవ్వండి లేదా రెండూ ఖాళీగా ఉంచండి. స్థిర మొత్తమైతే రెండుసార్లు అదే ఇవ్వండి.',
  invalid: 'వివరాలు చూడండి. ఒక్కొక్కటి 50 అక్షరాల లోపు 20 నైపుణ్యాల వరకు ఇవ్వండి. చివరి తేదీ సరిచూడండి.',
  money: 'సరైన మొత్తాలను రెండు దశాంశ స్థానాల వరకు ఇవ్వండి. జీతం సున్నా కంటే ఎక్కువ ఉండాలి.',
  date: 'చివరి తేదీ (భారత కాలం)', deadline: 'ఎంచుకున్న రోజు ముగింపులో ప్రకటన గడువు ముగుస్తుంది.',
  comma: 'నైపుణ్యాలను కామాతో వేరు చేయండి.', saved: 'ముసాయిదా సేవ్ అయింది', preview: 'ప్రకటన ముందస్తు రూపం',
  DRAFT: 'ముసాయిదా', PENDING: 'సమీక్షలో ఉంది', PUBLISHED: 'ప్రచురించారు', CLOSED: 'మూసివేశారు', EXPIRED: 'గడువు ముగిసింది',
  missing: 'పూర్తి చేయాలి', suspended: 'వ్యాపారాన్ని నిలిపివేసినందున మార్పులు చేయలేరు.',
}
export function useListingCopy() { return useLabels().lang === 'te' ? te : en }
