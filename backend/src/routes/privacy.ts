import { Router } from 'express';
import { config } from '../config';

export const privacyRouter = Router();

type Lang = 'en' | 'si' | 'ta';

interface Section {
  h: string;
  p: string[];
}

interface Page {
  title: string;
  updated: string;
  intro: string;
  sections: Section[];
  contactLine: string;
}

const UPDATED = '2026-11-11';

const LABELS: Record<Lang, string> = { en: 'English', si: 'සිංහල', ta: 'தமிழ்' };

const PAGES: Record<Lang, Page> = {
  en: {
    title: 'RideProfit Privacy Policy',
    updated: `Last updated: ${UPDATED}`,
    intro:
      'RideProfit is an Android app that shows PickMe and Uber drivers in Sri Lanka how profitable a ride request is. This page explains what the app reads, what it stores and what leaves your phone.',
    sections: [
      {
        h: 'What the app reads on your phone',
        p: [
          'RideProfit uses the Android Accessibility Service only to read the ride-request screens of the PickMe and Uber driver apps. It looks for numbers: the fare, the trip distance, the pickup distance and the trip time.',
          'It does not read any other app, and it does not read passwords, messages, passenger names or phone numbers. It never taps, swipes or accepts a ride for you.',
        ],
      },
      {
        h: 'What is stored on your phone',
        p: [
          'For each request it rates, the app saves the numbers above, the profit it calculated, the app (PickMe or Uber), your vehicle type and the time. It also saves your vehicle running costs, commission rates, daily goal and settings. This stays on your phone unless you use cloud backup (see below). Uninstalling the app deletes it.',
        ],
      },
      {
        h: 'What leaves your phone',
        p: [
          'Plan check: the app sends your driver key to our server to find out whether your free trial or Pro plan is active.',
          'Cloud backup (Pro plan only): the numbers of each rated request (fare, distance, profit per km, rating colour, app, vehicle type, time) are uploaded to our server so you can see them on the dashboard.',
          'Fuel prices and update check: the app downloads the current fuel prices and the latest app version. No personal data is sent with these.',
          'We do not upload your location, contacts, photos, passenger details or the screen contents. We do not sell your data and we do not show advertisements.',
        ],
      },
      {
        h: 'Payments',
        p: [
          'Pro is paid by bank transfer. You send the receipt to us on WhatsApp, and we record the amount, date and plan against your driver account so that your access can be activated. We do not collect card details.',
        ],
      },
      {
        h: 'Permissions',
        p: [
          'Accessibility Service: read the PickMe and Uber ride-request numbers. Display over other apps: show the profit card. Notifications: keep the card running in the background. Internet: plan check, fuel prices, backup. Vibration: ride alerts. Start at boot: restore the card after a restart.',
          'The app explains each permission before it asks. You can switch any of them off in Android Settings, but the app then cannot work fully.',
        ],
      },
      {
        h: 'Keeping and deleting your data',
        p: [
          'Backed-up trips and your plan records are kept while your account exists. To have your account and backed-up data deleted, contact us and we will delete it. Data on your phone is deleted when you uninstall the app.',
        ],
      },
      {
        h: 'Changes',
        p: ['If this policy changes, the date at the top changes. Important changes will also be shown in the app.'],
      },
    ],
    contactLine: 'Contact (WhatsApp):',
  },
  si: {
    title: 'RideProfit පෞද්ගලිකත්ව ප්‍රතිපත්තිය',
    updated: `අවසන් යාවත්කාලීන කළේ: ${UPDATED}`,
    intro:
      'RideProfit යනු ශ්‍රී ලංකාවේ PickMe සහ Uber රියදුරන්ට ride එකක් කොතරම් ලාභදායීදැයි පෙන්වන Android යෙදුමකි. යෙදුම කියවන්නේ කුමක්ද, ගබඩා කරන්නේ කුමක්ද, ඔබේ දුරකථනයෙන් පිටතට යන්නේ කුමක්ද යන්න මෙම පිටුවෙන් පැහැදිලි කරයි.',
    sections: [
      {
        h: 'ඔබේ දුරකථනයේ යෙදුම කියවන දේ',
        p: [
          'RideProfit Android Accessibility Service එක භාවිත කරන්නේ PickMe සහ Uber රියදුරු යෙදුම්වල ride request තිරයන් කියවීමට පමණි. එය සොයන්නේ ඉලක්කම් පමණි: ගාස්තුව, ගමන් දුර, pickup දුර සහ ගමන් කාලය.',
          'වෙනත් කිසිදු යෙදුමක් එය කියවන්නේ නැත. මුරපද, පණිවිඩ, මගියාගේ නම් හෝ දුරකථන අංක කියවන්නේද නැත. එය ඔබ වෙනුවෙන් ස්පර්ශ කිරීමක්, swipe කිරීමක් හෝ ride එකක් භාර ගැනීමක් කිසිදා නොකරයි.',
        ],
      },
      {
        h: 'ඔබේ දුරකථනයේ ගබඩා වන දේ',
        p: [
          'එය ඇගයූ සෑම request එකක් සඳහාම, ඉහත ඉලක්කම්, ගණනය කළ ලාභය, යෙදුම (PickMe හෝ Uber), ඔබේ වාහන වර්ගය සහ වේලාව යෙදුම සුරකියි. ඔබේ වාහන ධාවන වියදම්, commission අනුපාත, දෛනික ඉලක්කය සහ සැකසුම්ද සුරකියි. ඔබ cloud backup භාවිත නොකරන තාක් මේවා ඔබේ දුරකථනයේම පවතී. යෙදුම ඉවත් කළ විට මේවා මැකේ.',
        ],
      },
      {
        h: 'ඔබේ දුරකථනයෙන් පිටතට යන දේ',
        p: [
          'Plan පරීක්ෂාව: ඔබේ නොමිලේ trial එක හෝ Pro plan එක සක්‍රියදැයි දැනගැනීමට යෙදුම ඔබේ රියදුරු යතුර අපගේ සේවාදායකයට යවයි.',
          'Cloud backup (Pro plan පමණි): ඇගයූ සෑම request එකකම ඉලක්කම් (ගාස්තුව, දුර, කිලෝමීටරයකට ලාභය, ඇගයීම් වර්ණය, යෙදුම, වාහන වර්ගය, වේලාව) dashboard එකේ බැලීමට අපගේ සේවාදායකයට උඩුගත කරයි.',
          'ඉන්ධන මිල සහ යාවත්කාලීන පරීක්ෂාව: යෙදුම වත්මන් ඉන්ධන මිල සහ නවතම යෙදුම් අනුවාදය බාගනී. මේවා සමඟ පෞද්ගලික දත්ත කිසිවක් නොයැවේ.',
          'ඔබේ ස්ථානය, සම්බන්ධතා, ඡායාරූප, මගියාගේ විස්තර හෝ තිරයේ අන්තර්ගතය අපි උඩුගත නොකරමු. ඔබේ දත්ත විකුණන්නේද නැත, දැන්වීම් පෙන්වන්නේද නැත.',
        ],
      },
      {
        h: 'ගෙවීම්',
        p: [
          'Pro සඳහා ගෙවන්නේ බැංකු හුවමාරුවෙනි. ඔබ රිසිට්පත WhatsApp මගින් අපට එවයි. ඔබේ ප්‍රවේශය සක්‍රීය කිරීමට, අපි මුදල, දිනය සහ plan එක ඔබේ රියදුරු ගිණුමට සටහන් කරමු. කාඩ්පත් විස්තර අපි රැස් නොකරමු.',
        ],
      },
      {
        h: 'අවසර',
        p: [
          'Accessibility Service: PickMe සහ Uber ride request ඉලක්කම් කියවීමට. වෙනත් යෙදුම් මත පෙන්වීම: ලාභ කාඩ්පත පෙන්වීමට. දැනුම්දීම්: කාඩ්පත පසුබිමේ ක්‍රියාත්මකව තැබීමට. අන්තර්ජාලය: plan පරීක්ෂාව, ඉන්ධන මිල, backup. කම්පනය: ride අනතුරු ඇඟවීම්. ආරම්භයේදී ක්‍රියාත්මක වීම: නැවත ආරම්භ කළ පසු කාඩ්පත යළි පිහිටුවීමට.',
          'යෙදුම අවසරයක් ඉල්ලීමට පෙර එක් එක් අවසරය පැහැදිලි කරයි. ඔබට ඕනෑම එකක් Android Settings හි අක්‍රිය කළ හැකිය, නමුත් එවිට යෙදුමට සම්පූර්ණයෙන් ක්‍රියා කළ නොහැක.',
        ],
      },
      {
        h: 'දත්ත රඳවා ගැනීම සහ මැකීම',
        p: [
          'Backup කළ ගමන් සහ ඔබේ plan වාර්තා ඔබේ ගිණුම පවතින තාක් රැඳේ. ඔබේ ගිණුම සහ backup දත්ත මැකීමට අප අමතන්න, අපි ඒවා මකා දමමු. දුරකථනයේ ඇති දත්ත යෙදුම ඉවත් කළ විට මැකේ.',
        ],
      },
      {
        h: 'වෙනස්කම්',
        p: ['මෙම ප්‍රතිපත්තිය වෙනස් වුවහොත් ඉහළ දිනය වෙනස් වේ. වැදගත් වෙනස්කම් යෙදුමෙනුත් පෙන්වයි.'],
      },
    ],
    contactLine: 'සම්බන්ධ වන්න (WhatsApp):',
  },
  ta: {
    title: 'RideProfit தனியுரிமைக் கொள்கை',
    updated: `கடைசியாகப் புதுப்பிக்கப்பட்டது: ${UPDATED}`,
    intro:
      'RideProfit என்பது இலங்கையில் PickMe மற்றும் Uber ஓட்டுநர்களுக்கு ஒரு சவாரி எவ்வளவு லாபகரமானது என்பதைக் காட்டும் Android செயலி. இந்தச் செயலி எதைப் படிக்கிறது, எதைச் சேமிக்கிறது, உங்கள் தொலைபேசியிலிருந்து எது வெளியே செல்கிறது என்பதை இந்தப் பக்கம் விளக்குகிறது.',
    sections: [
      {
        h: 'உங்கள் தொலைபேசியில் செயலி படிப்பது',
        p: [
          'PickMe மற்றும் Uber ஓட்டுநர் செயலிகளின் சவாரி கோரிக்கைத் திரைகளைப் படிக்க மட்டுமே RideProfit Android Accessibility Service ஐப் பயன்படுத்துகிறது. அது எண்களை மட்டுமே தேடுகிறது: கட்டணம், பயண தூரம், பிக்அப் தூரம், பயண நேரம்.',
          'வேறு எந்தச் செயலியையும் அது படிக்காது. கடவுச்சொற்கள், செய்திகள், பயணிகளின் பெயர்கள் அல்லது தொலைபேசி எண்களையும் படிக்காது. உங்கள் சார்பாகத் தொடுவது, ஸ்வைப் செய்வது அல்லது சவாரியை ஏற்பது போன்றவற்றை அது ஒருபோதும் செய்யாது.',
        ],
      },
      {
        h: 'உங்கள் தொலைபேசியில் சேமிக்கப்படுவது',
        p: [
          'மதிப்பிடும் ஒவ்வொரு கோரிக்கைக்கும், மேற்கண்ட எண்கள், கணக்கிட்ட லாபம், செயலி (PickMe அல்லது Uber), உங்கள் வாகன வகை மற்றும் நேரத்தைச் செயலி சேமிக்கிறது. உங்கள் வாகன இயக்கச் செலவுகள், கமிஷன் விகிதங்கள், தினசரி இலக்கு மற்றும் அமைப்புகளையும் சேமிக்கிறது. நீங்கள் கிளவுட் காப்புப் பிரதியைப் பயன்படுத்தாத வரை இவை உங்கள் தொலைபேசியிலேயே இருக்கும். செயலியை நீக்கினால் இவை அழிந்துவிடும்.',
        ],
      },
      {
        h: 'உங்கள் தொலைபேசியிலிருந்து வெளியே செல்வது',
        p: [
          'திட்டச் சரிபார்ப்பு: உங்கள் இலவச சோதனை அல்லது Pro திட்டம் செயலில் உள்ளதா என அறிய, செயலி உங்கள் ஓட்டுநர் விசையை எங்கள் சேவையகத்திற்கு அனுப்புகிறது.',
          'கிளவுட் காப்புப் பிரதி (Pro திட்டம் மட்டும்): நீங்கள் dashboard இல் பார்க்கும் வகையில், மதிப்பிட்ட ஒவ்வொரு கோரிக்கையின் எண்களும் (கட்டணம், தூரம், கி.மீ. லாபம், மதிப்பீட்டு நிறம், செயலி, வாகன வகை, நேரம்) எங்கள் சேவையகத்திற்குப் பதிவேற்றப்படும்.',
          'எரிபொருள் விலை மற்றும் புதுப்பிப்புச் சரிபார்ப்பு: செயலி தற்போதைய எரிபொருள் விலைகளையும் சமீபத்திய செயலிப் பதிப்பையும் பதிவிறக்குகிறது. இவற்றுடன் தனிப்பட்ட தரவு எதுவும் அனுப்பப்படாது.',
          'உங்கள் இருப்பிடம், தொடர்புகள், புகைப்படங்கள், பயணிகளின் விவரங்கள் அல்லது திரை உள்ளடக்கத்தை நாங்கள் பதிவேற்றுவதில்லை. உங்கள் தரவை விற்பதில்லை, விளம்பரங்களையும் காட்டுவதில்லை.',
        ],
      },
      {
        h: 'கட்டணங்கள்',
        p: [
          'Pro க்கு வங்கிப் பரிமாற்றம் மூலம் கட்டணம் செலுத்துகிறீர்கள். ரசீதை WhatsApp மூலம் எங்களுக்கு அனுப்புகிறீர்கள். உங்கள் அணுகலைச் செயல்படுத்த, தொகை, தேதி மற்றும் திட்டத்தை உங்கள் ஓட்டுநர் கணக்கில் பதிவு செய்கிறோம். அட்டை விவரங்களை நாங்கள் சேகரிப்பதில்லை.',
        ],
      },
      {
        h: 'அனுமதிகள்',
        p: [
          'Accessibility Service: PickMe மற்றும் Uber சவாரி கோரிக்கை எண்களைப் படிக்க. பிற செயலிகளின் மேல் காட்டுதல்: லாப அட்டையைக் காட்ட. அறிவிப்புகள்: அட்டையைப் பின்னணியில் இயங்க வைக்க. இணையம்: திட்டச் சரிபார்ப்பு, எரிபொருள் விலை, காப்புப் பிரதி. அதிர்வு: சவாரி எச்சரிக்கைகள். தொடக்கத்தில் இயங்குதல்: மறுதொடக்கத்திற்குப் பின் அட்டையை மீட்க.',
          'ஒவ்வொரு அனுமதியையும் கேட்பதற்கு முன் செயலி விளக்குகிறது. எதையும் Android Settings இல் அணைக்கலாம், ஆனால் அப்போது செயலி முழுமையாக இயங்காது.',
        ],
      },
      {
        h: 'தரவைச் சேமித்தல் மற்றும் நீக்குதல்',
        p: [
          'காப்புப் பிரதி எடுத்த பயணங்களும் உங்கள் திட்டப் பதிவுகளும் உங்கள் கணக்கு இருக்கும் வரை வைக்கப்படும். உங்கள் கணக்கையும் காப்புப் பிரதி தரவையும் நீக்க எங்களைத் தொடர்பு கொள்ளுங்கள், நாங்கள் நீக்குவோம். தொலைபேசியில் உள்ள தரவு செயலியை நீக்கும்போது அழிந்துவிடும்.',
        ],
      },
      {
        h: 'மாற்றங்கள்',
        p: ['இந்தக் கொள்கை மாறினால் மேலே உள்ள தேதி மாறும். முக்கிய மாற்றங்கள் செயலியிலும் காட்டப்படும்.'],
      },
    ],
    contactLine: 'தொடர்புக்கு (WhatsApp):',
  },
};

const escapeHtml = (value: string): string =>
  value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

function renderPage(lang: Lang): string {
  const page = PAGES[lang];
  const whatsapp = config.WHATSAPP_NUMBER.replace(/\D/g, '');
  const contact = whatsapp ? `<p><strong>${escapeHtml(page.contactLine)}</strong> +${whatsapp}</p>` : '';
  const switcher = (['en', 'si', 'ta'] as const)
    .map((l) => (l === lang ? `<strong>${LABELS[l]}</strong>` : `<a href="?lang=${l}">${LABELS[l]}</a>`))
    .join(' · ');
  const body = page.sections
    .map((s) => `<h2>${escapeHtml(s.h)}</h2>${s.p.map((p) => `<p>${escapeHtml(p)}</p>`).join('')}`)
    .join('');
  return `<!doctype html>
<html lang="${lang}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${escapeHtml(page.title)}</title>
<style>body{font-family:system-ui,-apple-system,"Noto Sans Sinhala","Noto Sans Tamil",sans-serif;max-width:720px;margin:0 auto;padding:16px;line-height:1.6;color:#1a1a1a}
h1{font-size:1.5rem}h2{font-size:1.1rem;margin-top:1.6rem}a{color:#0a58ca}nav{margin:8px 0 16px}@media(prefers-color-scheme:dark){body{background:#121212;color:#e8e8e8}a{color:#8ab4f8}}</style>
</head><body><nav>${switcher}</nav><h1>${escapeHtml(page.title)}</h1><p><em>${escapeHtml(page.updated)}</em></p>
<p>${escapeHtml(page.intro)}</p>${body}${contact}</body></html>`;
}

/** GET /privacy?lang=en|si|ta - public privacy policy page (linked from the app). */
privacyRouter.get('/', (req, res) => {
  const requested = String(req.query.lang ?? 'en');
  const lang: Lang = requested === 'si' || requested === 'ta' ? requested : 'en';
  res.type('html').send(renderPage(lang));
});
