/**
 * Dashboard text in English, Sinhala and Tamil. `si` and `ta` are typed
 * against the keys of `en`, so a missing translation is a compile error.
 * Use {name} placeholders; see translate().
 *
 * Tamil text should be reviewed by a native speaker before wide use.
 */

export const LANGS = ['en', 'si', 'ta'] as const;
export type Lang = (typeof LANGS)[number];
export const DEFAULT_LANG: Lang = 'si';
export const LANG_LABELS: Record<Lang, string> = { en: 'English', si: 'සිංහල', ta: 'தமிழ்' };

export function isLang(value: string | undefined): value is Lang {
  return LANGS.includes(value as Lang);
}

/** BCP 47 locale for Intl date formatting. */
export const INTL_LOCALES: Record<Lang, string> = { en: 'en-GB', si: 'si-LK', ta: 'ta-LK' };

const en = {
  'nav.dashboard': 'Dashboard',
  'nav.trips': 'Trips',
  'nav.rates': 'Rates',
  'nav.billing': 'Payments',
  'nav.drivers': 'Drivers',
  'nav.language': 'Language',

  'common.cancel': 'Cancel',
  'common.close': 'Close',
  'common.search': 'Search',
  'common.clear': 'Clear',
  'common.people': 'drivers',

  'plan.monthly': 'Monthly',
  'plan.yearly': 'Yearly',

  'status.paid': 'Pro · until {date}',
  'status.trial': 'Trial · {days} days left',
  'status.admin': 'Admin',
  'status.expired': 'Free · expired',

  'billing.title': 'Payments and Pro',
  'billing.subtitle':
    'When a driver pays by bank transfer and sends the receipt on WhatsApp, check that the money reached your bank account, then give Pro here.',
  'billing.tile.paid': 'Pro (paid)',
  'billing.tile.trial': 'Trial (14 days)',
  'billing.tile.expired': 'Expired (free)',
  'billing.tile.income': 'Income this month',
  'billing.tile.incomeHint': 'Voided payments are not counted',
  'billing.find.title': 'Find a driver',
  'billing.find.subtitle': 'Type a name, or the RP-XXXXXX code from the bank transfer remarks.',
  'billing.find.placeholder': 'Name or RP-K3X9QZ',
  'billing.find.noMatch': 'No matching driver.',
  'billing.find.none': 'No drivers yet.',
  'billing.driver.inactive': '(inactive)',
  'billing.driver.added': 'Added {date}',
  'billing.ledger.title': 'Payment list',
  'billing.ledger.month': 'Month',
  'billing.ledger.show': 'Show',
  'billing.ledger.total': 'Total for this month:',
  'billing.ledger.empty': 'No payments this month.',
  'billing.col.date': 'Date',
  'billing.col.driver': 'Driver',
  'billing.col.plan': 'Plan',
  'billing.col.amount': 'Amount (Rs.)',
  'billing.col.expires': 'Pro ends',
  'billing.pager.prev': '← Previous',
  'billing.pager.next': 'Next →',

  'grant.open': 'Give Pro',
  'grant.planLegend': 'Plan',
  'grant.planOption': '{plan} · Rs. {price} · {days} days',
  'grant.amountLabel': 'Amount received (Rs.). Change only if you gave a discount',
  'grant.noteLabel': 'Note (optional)',
  'grant.notePlaceholder': 'e.g. BOC slip, 10/11',
  'grant.preview': 'New Pro end date: {date}',
  'grant.confirmCheck': 'I checked my bank app and confirm the money reached my account.',
  'grant.submit': 'Activate Pro',
  'grant.saving': 'Saving…',
  'grant.success': 'Pro activated until {date}.',
  'grant.whatsapp': 'Send WhatsApp message',
  'grant.another': 'Add another payment',
  'grant.waMessage':
    'Hello {name}, your payment was received, thank you! RideProfit Pro is active until {date}. Open the Home screen in the app and pull to refresh.',
  'grant.err.confirm': 'Please confirm the money reached your bank account (tick the box).',
  'grant.err.plan': 'Choose a plan.',
  'grant.err.form': 'Please reopen the form.',
  'grant.err.note': 'The note is too long (max 300 characters).',
  'grant.err.amount': 'The amount must be a whole number in rupees.',

  'void.open': 'Void',
  'void.placeholder': 'Reason (e.g. wrong driver)',
  'void.reasonLabel': 'Reason for voiding',
  'void.confirm': 'Confirm',
  'void.no': 'No',
  'void.voided': 'Voided: {reason}',
  'void.err.reason': 'Write a reason (3-300 characters).',

  'drivers.title': 'Drivers',
  'drivers.subtitle':
    'Create driver accounts, deactivate them, or replace a lost API key. Every new driver starts with a 14-day Pro trial.',
  'drivers.create.title': 'Add a driver',
  'drivers.create.name': 'Driver name',
  'drivers.create.placeholder': 'e.g. Kamal (Tuk)',
  'drivers.create.submit': 'Create account',
  'drivers.create.creating': 'Creating…',
  'drivers.err.name': 'Enter a name (1-80 characters).',
  'drivers.list.title': 'All drivers',
  'drivers.deactivate': 'Deactivate',
  'drivers.activate': 'Reactivate',
  'drivers.rotate': 'New API key',
  'drivers.rotateConfirm': 'The old API key stops working immediately. Continue?',
  'drivers.deactivateConfirm': 'This driver will no longer be able to sign in. Continue?',
  'drivers.empty': 'No drivers yet. Add the first one above.',
  'drivers.key.title': 'API key for {name}',
  'drivers.key.warn': 'This key is shown only once. Copy it now and send it to the driver; it cannot be shown again.',
  'drivers.key.copy': 'Copy',
  'drivers.key.copied': 'Copied',
  'drivers.key.whatsapp': 'Send on WhatsApp',
  'drivers.key.dismiss': 'Done',
  'drivers.key.waMessage':
    'Hello {name}, your RideProfit API key is: {key}\nIn the app go to Settings and paste it into the API key field. Do not share it with anyone.',
} as const;

export type MessageKey = keyof typeof en;
type Dict = Record<MessageKey, string>;

const si: Dict = {
  'nav.dashboard': 'Dashboard',
  'nav.trips': 'Trips',
  'nav.rates': 'Rates',
  'nav.billing': 'ගෙවීම්',
  'nav.drivers': 'Drivers',
  'nav.language': 'භාෂාව',

  'common.cancel': 'අවලංගු කරන්න',
  'common.close': 'වසන්න',
  'common.search': 'හොයන්න',
  'common.clear': 'මකන්න',
  'common.people': 'දෙනා',

  'plan.monthly': 'මාසික',
  'plan.yearly': 'වාර්ෂික',

  'status.paid': 'Pro · {date} දක්වා',
  'status.trial': 'අත්හදා බැලීම · දින {days}ක් ඉතිරියි',
  'status.admin': 'Admin',
  'status.expired': 'නොමිලේ · කාලය ඉවරයි',

  'billing.title': 'ගෙවීම් සහ Pro',
  'billing.subtitle':
    'Driver කෙනෙක් බැංකුවෙන් ගෙවලා receipt එක WhatsApp කළාම, ඔබේ බැංකු ගිණුමට සල්ලි ආවාද බලලා මෙතනින් Pro දෙන්න.',
  'billing.tile.paid': 'Pro (ගෙවූ)',
  'billing.tile.trial': 'අත්හදා බැලීම (දින 14)',
  'billing.tile.expired': 'කාලය ඉවර වුණු (නොමිලේ)',
  'billing.tile.income': 'මේ මාසයේ ආදායම',
  'billing.tile.incomeHint': 'අහෝසි කළ ගෙවීම් ඇතුළත් නැහැ',
  'billing.find.title': 'Driver කෙනෙක් හොයන්න',
  'billing.find.subtitle': 'නම හෝ බැංකු remarks එකේ තියෙන RP-XXXXXX code එක ගහන්න.',
  'billing.find.placeholder': 'නම හෝ RP-K3X9QZ',
  'billing.find.noMatch': 'ගැලපෙන driver කෙනෙක් නැහැ.',
  'billing.find.none': 'තවම driver කෙනෙක් නැහැ.',
  'billing.driver.inactive': '(අක්‍රීයයි)',
  'billing.driver.added': 'එකතු වුණේ {date}',
  'billing.ledger.title': 'ගෙවීම් ලැයිස්තුව',
  'billing.ledger.month': 'මාසය',
  'billing.ledger.show': 'පෙන්වන්න',
  'billing.ledger.total': 'මේ මාසයේ එකතුව:',
  'billing.ledger.empty': 'මේ මාසයේ ගෙවීම් නැහැ.',
  'billing.col.date': 'දිනය',
  'billing.col.driver': 'Driver',
  'billing.col.plan': 'Plan',
  'billing.col.amount': 'මුදල (රු.)',
  'billing.col.expires': 'Pro ඉවර වෙන්නේ',
  'billing.pager.prev': '← කලින්',
  'billing.pager.next': 'ඊළඟ →',

  'grant.open': 'Pro දෙන්න',
  'grant.planLegend': 'Plan එක',
  'grant.planOption': '{plan} · රු. {price} · දින {days}',
  'grant.amountLabel': 'ලැබුණු මුදල (රු.). වට්ටමක් දුන්නොත් පමණක් වෙනස් කරන්න',
  'grant.noteLabel': 'සටහන (අවශ්‍ය නම්)',
  'grant.notePlaceholder': 'උදා: BOC slip, 10/11',
  'grant.preview': 'අලුත් Pro කාලය ඉවර වෙන්නේ: {date}',
  'grant.confirmCheck': 'මගේ බැංකු ගිණුමට සල්ලි ආපු බව මම බැංකු app එකෙන් බලලා තහවුරු කළා.',
  'grant.submit': 'Pro active කරන්න',
  'grant.saving': 'සුරකිමින්…',
  'grant.success': 'Pro active කළා. {date} දක්වා.',
  'grant.whatsapp': 'WhatsApp පණිවිඩය යවන්න',
  'grant.another': 'තව ගෙවීමක් එකතු කරන්න',
  'grant.waMessage':
    'ආයුබෝවන් {name}, ඔබේ ගෙවීම ලැබුණා, ස්තූතියි! RideProfit Pro {date} දක්වා සක්‍රීයයි. App එකේ Home screen එකට ගිහින් refresh කරන්න.',
  'grant.err.confirm': 'බැංකු ගිණුමට සල්ලි ආපු බව තහවුරු කරන්න (tick කරන්න).',
  'grant.err.plan': 'Plan එකක් තෝරන්න.',
  'grant.err.form': 'Form එක නැවත open කරන්න.',
  'grant.err.note': 'සටහන අකුරු 300 ට වඩා දිග වැඩියි.',
  'grant.err.amount': 'මුදල නිවැරදි පූර්ණ සංඛ්‍යාවක් (රු.) විය යුතුයි.',

  'void.open': 'අහෝසි කරන්න',
  'void.placeholder': 'හේතුව (උදා: වැරදි driver)',
  'void.reasonLabel': 'අහෝසි කරන හේතුව',
  'void.confirm': 'තහවුරු කරන්න',
  'void.no': 'එපා',
  'void.voided': 'අහෝසි කළා: {reason}',
  'void.err.reason': 'හේතුව අකුරු 3-300 අතර ලියන්න.',

  'drivers.title': 'Drivers',
  'drivers.subtitle':
    'Driver ගිණුම් හදන්න, නවත්තන්න, නැති වුණු API key එකක් වෙනුවට අලුත් එකක් දෙන්න. අලුතින් හදන හැම driver කෙනෙක්ටම දින 14ක Pro trial එකක් ලැබෙනවා.',
  'drivers.create.title': 'Driver කෙනෙක් එකතු කරන්න',
  'drivers.create.name': 'Driver ගේ නම',
  'drivers.create.placeholder': 'උදා: Kamal (Tuk)',
  'drivers.create.submit': 'ගිණුම හදන්න',
  'drivers.create.creating': 'හදමින්…',
  'drivers.err.name': 'නමක් ඇතුල් කරන්න (අකුරු 1-80).',
  'drivers.list.title': 'සියලුම drivers',
  'drivers.deactivate': 'නවත්තන්න',
  'drivers.activate': 'නැවත සක්‍රීය කරන්න',
  'drivers.rotate': 'අලුත් API key',
  'drivers.rotateConfirm': 'පරණ API key එක ඉක්මනින්ම වැඩ කරන්නේ නැති වෙනවා. ඉදිරියට යන්නද?',
  'drivers.deactivateConfirm': 'මේ driver ට තවදුරටත් sign in වෙන්න බැහැ. ඉදිරියට යන්නද?',
  'drivers.empty': 'තවම driver කෙනෙක් නැහැ. ඉහළින් පළමු කෙනා එකතු කරන්න.',
  'drivers.key.title': '{name} ගේ API key එක',
  'drivers.key.warn':
    'මේ key එක පෙන්වන්නේ එක පාරයි. දැන්ම copy කරලා driver ට එවන්න, ආයෙ පෙන්වන්න බැහැ.',
  'drivers.key.copy': 'Copy කරන්න',
  'drivers.key.copied': 'Copy වුණා',
  'drivers.key.whatsapp': 'WhatsApp එකෙන් යවන්න',
  'drivers.key.dismiss': 'ඉවරයි',
  'drivers.key.waMessage':
    'ආයුබෝවන් {name}, ඔබේ RideProfit API key එක: {key}\nApp එකේ Settings වලට ගිහින් API key කොටුවට මේක paste කරන්න. මේක වෙන කාටවත් දෙන්න එපා.',
};

const ta: Dict = {
  'nav.dashboard': 'டாஷ்போர்டு',
  'nav.trips': 'பயணங்கள்',
  'nav.rates': 'கட்டணங்கள்',
  'nav.billing': 'கொடுப்பனவுகள்',
  'nav.drivers': 'ஓட்டுநர்கள்',
  'nav.language': 'மொழி',

  'common.cancel': 'ரத்து செய்',
  'common.close': 'மூடு',
  'common.search': 'தேடு',
  'common.clear': 'அழி',
  'common.people': 'பேர்',

  'plan.monthly': 'மாதாந்திரம்',
  'plan.yearly': 'வருடாந்திரம்',

  'status.paid': 'Pro · {date} வரை',
  'status.trial': 'சோதனை · {days} நாட்கள் உள்ளன',
  'status.admin': 'நிர்வாகி',
  'status.expired': 'இலவசம் · காலாவதி',

  'billing.title': 'கொடுப்பனவுகளும் Pro-வும்',
  'billing.subtitle':
    'ஓட்டுநர் வங்கிப் பரிமாற்றம் மூலம் செலுத்தி ரசீதை WhatsApp-இல் அனுப்பியதும், பணம் உங்கள் வங்கிக் கணக்கில் வந்துள்ளதா எனப் பார்த்து, இங்கே Pro வழங்கவும்.',
  'billing.tile.paid': 'Pro (செலுத்தியவர்)',
  'billing.tile.trial': 'சோதனை (14 நாட்கள்)',
  'billing.tile.expired': 'காலாவதியானவர் (இலவசம்)',
  'billing.tile.income': 'இந்த மாத வருமானம்',
  'billing.tile.incomeHint': 'ரத்து செய்த கொடுப்பனவுகள் சேர்க்கப்படவில்லை',
  'billing.find.title': 'ஓட்டுநரைத் தேடுக',
  'billing.find.subtitle': 'பெயரை அல்லது வங்கிப் பரிமாற்றக் குறிப்பில் உள்ள RP-XXXXXX குறியீட்டை உள்ளிடவும்.',
  'billing.find.placeholder': 'பெயர் அல்லது RP-K3X9QZ',
  'billing.find.noMatch': 'பொருந்தும் ஓட்டுநர் இல்லை.',
  'billing.find.none': 'இன்னும் ஓட்டுநர்கள் இல்லை.',
  'billing.driver.inactive': '(செயலற்றது)',
  'billing.driver.added': '{date} அன்று சேர்க்கப்பட்டது',
  'billing.ledger.title': 'கொடுப்பனவுப் பட்டியல்',
  'billing.ledger.month': 'மாதம்',
  'billing.ledger.show': 'காட்டு',
  'billing.ledger.total': 'இந்த மாதத் தொகை:',
  'billing.ledger.empty': 'இந்த மாதம் கொடுப்பனவுகள் இல்லை.',
  'billing.col.date': 'திகதி',
  'billing.col.driver': 'ஓட்டுநர்',
  'billing.col.plan': 'திட்டம்',
  'billing.col.amount': 'தொகை (ரூ.)',
  'billing.col.expires': 'Pro முடிவு',
  'billing.pager.prev': '← முந்தையது',
  'billing.pager.next': 'அடுத்தது →',

  'grant.open': 'Pro வழங்கு',
  'grant.planLegend': 'திட்டம்',
  'grant.planOption': '{plan} · ரூ. {price} · {days} நாட்கள்',
  'grant.amountLabel': 'பெற்ற தொகை (ரூ.). தள்ளுபடி கொடுத்தால் மட்டும் மாற்றவும்',
  'grant.noteLabel': 'குறிப்பு (விருப்பம்)',
  'grant.notePlaceholder': 'எ.கா: BOC slip, 10/11',
  'grant.preview': 'புதிய Pro முடிவு திகதி: {date}',
  'grant.confirmCheck': 'எனது வங்கிச் செயலியில் பார்த்து, பணம் என் கணக்கில் வந்ததை உறுதிப்படுத்துகிறேன்.',
  'grant.submit': 'Pro செயல்படுத்து',
  'grant.saving': 'சேமிக்கிறது…',
  'grant.success': 'Pro {date} வரை செயல்படுத்தப்பட்டது.',
  'grant.whatsapp': 'WhatsApp செய்தி அனுப்பு',
  'grant.another': 'மற்றொரு கொடுப்பனவைச் சேர்',
  'grant.waMessage':
    'வணக்கம் {name}, உங்கள் கொடுப்பனவு கிடைத்தது, நன்றி! RideProfit Pro {date} வரை செயலில் உள்ளது. செயலியின் முகப்புத் திரைக்குச் சென்று refresh செய்யவும்.',
  'grant.err.confirm': 'பணம் உங்கள் வங்கிக் கணக்கில் வந்ததை உறுதிப்படுத்தவும் (பெட்டியைத் தேர்வு செய்யவும்).',
  'grant.err.plan': 'ஒரு திட்டத்தைத் தேர்ந்தெடுக்கவும்.',
  'grant.err.form': 'படிவத்தை மீண்டும் திறக்கவும்.',
  'grant.err.note': 'குறிப்பு மிக நீளமாக உள்ளது (அதிகபட்சம் 300 எழுத்துகள்).',
  'grant.err.amount': 'தொகை ரூபாயில் முழு எண்ணாக இருக்க வேண்டும்.',

  'void.open': 'ரத்து செய்',
  'void.placeholder': 'காரணம் (எ.கா: தவறான ஓட்டுநர்)',
  'void.reasonLabel': 'ரத்து செய்வதற்கான காரணம்',
  'void.confirm': 'உறுதிப்படுத்து',
  'void.no': 'வேண்டாம்',
  'void.voided': 'ரத்து செய்யப்பட்டது: {reason}',
  'void.err.reason': 'காரணத்தை 3-300 எழுத்துகளில் எழுதவும்.',

  'drivers.title': 'ஓட்டுநர்கள்',
  'drivers.subtitle':
    'ஓட்டுநர் கணக்குகளை உருவாக்கலாம், முடக்கலாம், தொலைந்த API key-க்குப் பதிலாக புதியதை வழங்கலாம். புதிதாக உருவாக்கப்படும் ஒவ்வொரு ஓட்டுநருக்கும் 14 நாள் Pro சோதனை கிடைக்கும்.',
  'drivers.create.title': 'ஓட்டுநரைச் சேர்க்கவும்',
  'drivers.create.name': 'ஓட்டுநரின் பெயர்',
  'drivers.create.placeholder': 'எ.கா: Kamal (Tuk)',
  'drivers.create.submit': 'கணக்கை உருவாக்கு',
  'drivers.create.creating': 'உருவாக்குகிறது…',
  'drivers.err.name': 'பெயரை உள்ளிடவும் (1-80 எழுத்துகள்).',
  'drivers.list.title': 'அனைத்து ஓட்டுநர்கள்',
  'drivers.deactivate': 'முடக்கு',
  'drivers.activate': 'மீண்டும் செயல்படுத்து',
  'drivers.rotate': 'புதிய API key',
  'drivers.rotateConfirm': 'பழைய API key உடனடியாகச் செயலிழக்கும். தொடரலாமா?',
  'drivers.deactivateConfirm': 'இந்த ஓட்டுநர் இனி உள்நுழைய முடியாது. தொடரலாமா?',
  'drivers.empty': 'இன்னும் ஓட்டுநர்கள் இல்லை. மேலே முதல் ஓட்டுநரைச் சேர்க்கவும்.',
  'drivers.key.title': '{name} இன் API key',
  'drivers.key.warn':
    'இந்த key ஒரே ஒருமுறை மட்டுமே காட்டப்படும். இப்போதே நகலெடுத்து ஓட்டுநருக்கு அனுப்பவும்; மீண்டும் காட்ட முடியாது.',
  'drivers.key.copy': 'நகலெடு',
  'drivers.key.copied': 'நகலெடுக்கப்பட்டது',
  'drivers.key.whatsapp': 'WhatsApp-இல் அனுப்பு',
  'drivers.key.dismiss': 'முடிந்தது',
  'drivers.key.waMessage':
    'வணக்கம் {name}, உங்கள் RideProfit API key: {key}\nசெயலியில் Settings-க்குச் சென்று API key பெட்டியில் இதை paste செய்யவும். இதை வேறு யாருடனும் பகிர வேண்டாம்.',
};

export const messages: Record<Lang, Dict> = { en, si, ta };

export type Vars = Record<string, string | number>;
export type TFn = (key: MessageKey, vars?: Vars) => string;

/** Replaces {name} placeholders. Unknown placeholders are left as written. */
export function translate(lang: Lang, key: MessageKey, vars?: Vars): string {
  const template = messages[lang][key];
  if (!vars) return template;
  return template.replace(/\{(\w+)\}/g, (match, name: string) => (name in vars ? String(vars[name]) : match));
}

export function makeT(lang: Lang): TFn {
  return (key, vars) => translate(lang, key, vars);
}
