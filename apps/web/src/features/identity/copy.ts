import { useLabels } from '../../locales/labels'
import { AccountError } from '../../api/identity'

const en = {
  signIn: 'Sign in', signOut: 'Sign out', profile: 'My profile', welcome: 'Sign in to EB',
  intro: 'Use a one-time code to sign in or create your account.',
  local: 'Local demo', demo: 'Choose two digits from 00 to 99. Use 97 for sample businesses and 98 for review. Anyone using the same digits can reopen this demo profile. Use fictional data only. No SMS is sent.',
  phone: 'Phone number', suffix: 'Last two digits', send: 'Get code', code: '6-digit code',
  check: 'Enter your code', sent: 'Your code is for', expires: 'It expires in five minutes.',
  verify: 'Verify and continue', resend: 'Get a new code', edit: 'Change number',
  open: 'Open test inbox', inbox: 'Test inbox', example: 'This code is for this browser only.',
  disabled: 'Sign-in is unavailable. You can still explore all opportunities.', invalid: 'Enter all the required digits.',
  error: 'Couldn’t complete the request. Check your connection and try again.',
  wrong: 'Invalid or expired code. Check the digits or request a new code.',
  limited: 'Too many attempts. Try again in 10 minutes.', expired: 'Your session changed. Sign in again.',
  reload: 'Reload profile', stale: 'This profile changed in another tab. Reload to see the latest version before editing.',
  validation: 'Check your entries. Use a valid name, locality and budget.',
  name: 'Display name', about: 'About you', personal: 'Your phone number and budget stay off public listings.',
  language: 'Preferred language', locality: 'Preferred locality', any: 'No preference', skills: 'Skills',
  interests: 'Interests', experience: 'Experience', budget: 'Maximum investment (₹)', optional: 'Optional',
  interestsHint: 'Retail, food service', skillsHint: 'Customer service, baking', expHint: 'Describe your work or training.',
  tags: 'Separate entries with commas. Up to 20 per field, 50 characters each.',
  tooMany: 'Use up to 20 entries of 50 characters each per field.',
  budgetHint: 'Leave blank to skip this preference. A zero budget means no upfront investment.',
  save: 'Save profile', saved: 'Profile saved', finish: 'Set up your profile', explore: 'Explore opportunities',
  prefs: 'Skills and preferences', SEEKER: 'Opportunity seeker', OWNER: 'Business owner', ADMIN: 'Administrator',
  invalidBudget: 'Use zero or a positive amount with up to two decimal places, or leave this blank.',
  missing: 'Enter a display name.', signoutFailed: 'Sign-out could not be confirmed. Try again.',
}
const te: typeof en = {
  signIn: 'సైన్ ఇన్', signOut: 'సైన్ అవుట్', profile: 'నా ప్రొఫైల్', welcome: 'ఈబీలో సైన్ ఇన్ చేయండి',
  intro: 'కోడ్‌తో సైన్ ఇన్ చేయండి లేదా ఖాతా సృష్టించండి.',
  local: 'స్థానిక డెమో', demo: '00–99 మధ్య రెండు అంకెలు ఎంచుకోండి. నమూనా వ్యాపారాలకు 97, సమీక్షకు 98 వాడండి. ఇవే అంకెలతో ఎవరైనా ఈ ప్రొఫైల్ చూడగలరు. కల్పిత వివరాలు మాత్రమే వాడండి. ఎస్‌ఎంఎస్ పంపము.',
  phone: 'ఫోన్ నంబర్', suffix: 'చివరి రెండు అంకెలు', send: 'కోడ్ పొందండి', code: '6 అంకెల కోడ్',
  check: 'కోడ్ నమోదు చేయండి', sent: 'ఈ నంబర్ కోసం కోడ్', expires: 'ఐదు నిమిషాల్లో గడువు ముగుస్తుంది.',
  verify: 'నిర్ధారించి కొనసాగండి', resend: 'కొత్త కోడ్ పొందండి', edit: 'నంబర్ మార్చండి',
  open: 'టెస్ట్ ఇన్‌బాక్స్ తెరవండి', inbox: 'టెస్ట్ ఇన్‌బాక్స్', example: 'ఈ కోడ్ ఈ బ్రౌజర్‌లో మాత్రమే పనిచేస్తుంది.',
  disabled: 'సైన్ ఇన్ అందుబాటులో లేదు. అవకాశాలు చూడవచ్చు.', invalid: 'అవసరమైన అంకెలన్నీ నమోదు చేయండి.',
  error: 'కనెక్షన్ చూసి మళ్లీ ప్రయత్నించండి.', wrong: 'కోడ్ తప్పు లేదా గడువు ముగిసింది. మళ్లీ ప్రయత్నించండి.',
  limited: 'చాలా ప్రయత్నాలు చేశారు. 10 నిమిషాల తర్వాత ప్రయత్నించండి.', expired: 'మళ్లీ సైన్ ఇన్ చేయండి.',
  reload: 'ప్రొఫైల్ మళ్లీ తెరవండి', stale: 'వేరే ట్యాబ్‌లో మార్పులు జరిగాయి. తాజా ప్రొఫైల్ మళ్లీ తెరవండి.',
  validation: 'పేరు, ప్రాంతం, బడ్జెట్ వివరాలు సరిచూడండి.',
  name: 'కనిపించే పేరు', about: 'మీ వివరాలు', personal: 'ఫోన్ నంబర్, బడ్జెట్ ప్రకటనల్లో కనిపించవు.',
  language: 'ఇష్టమైన భాష', locality: 'ఇష్టమైన ప్రాంతం', any: 'ఏదైనా', skills: 'నైపుణ్యాలు',
  interests: 'ఆసక్తులు', experience: 'అనుభవం', budget: 'గరిష్ఠ పెట్టుబడి (₹)', optional: 'ఐచ్ఛికం',
  interestsHint: 'రిటైల్, ఆహార సేవలు', skillsHint: 'కస్టమర్ సేవ, బేకింగ్', expHint: 'మీ పని లేదా శిక్షణ గురించి రాయండి.',
  tags: 'కామాతో వేరు చేయండి. ఒక్కో విభాగంలో 20 వరకు, ఒక్కోదానికి 50 అక్షరాలు.',
  tooMany: 'ఒక్కో విభాగంలో గరిష్ఠంగా 20 అంశాలు, ఒక్కోదానికి 50 అక్షరాలు.',
  budgetHint: 'పరిమితి లేకపోతే ఖాళీగా ఉంచండి. ముందస్తు పెట్టుబడి లేకపోతే సున్నా నమోదు చేయండి.',
  save: 'సేవ్ చేయండి', saved: 'ప్రొఫైల్ సేవ్ అయింది', finish: 'ప్రొఫైల్ పూర్తి చేయండి', explore: 'అవకాశాలు చూడండి',
  prefs: 'నైపుణ్యాలు, ప్రాధాన్యతలు', SEEKER: 'అవకాశాలు వెతికేవారు', OWNER: 'వ్యాపార యజమాని', ADMIN: 'నిర్వాహకుడు',
  invalidBudget: 'సున్నా లేదా అంతకంటే ఎక్కువ మొత్తాన్ని రెండు దశాంశ స్థానాలకు మించకుండా నమోదు చేయండి లేదా ఖాళీగా ఉంచండి.',
  missing: 'పేరు నమోదు చేయండి.', signoutFailed: 'సైన్ అవుట్ నిర్ధారణ కాలేదు. మళ్లీ ప్రయత్నించండి.',
}

export function useCopy() {
  const { lang } = useLabels()
  const c = lang === 'en' ? en : te
  function message(error: unknown) {
    if (!(error instanceof AccountError)) return c.error
    if (error.code === 'INVALID_CODE') return c.wrong
    if (error.status === 429) return c.limited
    if (error.status === 412) return c.stale
    if (error.status === 403 || error.status === 401) return c.expired
    if (error.status === 422 || error.status === 400) return c.validation
    return c.error
  }
  return { c, message }
}
