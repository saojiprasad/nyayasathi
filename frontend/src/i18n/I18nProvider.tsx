import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import type { LanguageCode } from '../types';

export const languages: Array<{ code: LanguageCode; name: string; nativeName: string }> = [
  { code: 'en', name: 'English', nativeName: 'English' },
  { code: 'hi', name: 'Hindi', nativeName: 'हिन्दी' },
  { code: 'bn', name: 'Bengali', nativeName: 'বাংলা' },
  { code: 'te', name: 'Telugu', nativeName: 'తెలుగు' },
  { code: 'mr', name: 'Marathi', nativeName: 'मराठी' },
  { code: 'ta', name: 'Tamil', nativeName: 'தமிழ்' },
  { code: 'gu', name: 'Gujarati', nativeName: 'ગુજરાતી' },
  { code: 'kn', name: 'Kannada', nativeName: 'ಕನ್ನಡ' },
  { code: 'ml', name: 'Malayalam', nativeName: 'മലയാളം' },
  { code: 'pa', name: 'Punjabi', nativeName: 'ਪੰਜਾਬੀ' }
];

type Key = 'nav.home' | 'nav.chat' | 'nav.documents' | 'nav.matters' | 'nav.lawyers' | 'nav.learn' | 'nav.profile' | 'common.language' | 'common.logout' | 'common.demo' | 'safety.title' | 'safety.copy' | 'chat.title' | 'chat.placeholder' | 'chat.send' | 'disclaimer';

const english: Record<Key, string> = {
  'nav.home': 'Home', 'nav.chat': 'Legal assistant', 'nav.documents': 'Documents', 'nav.matters': 'My matters', 'nav.lawyers': 'Find a lawyer', 'nav.learn': 'Learn', 'nav.profile': 'Profile & privacy',
  'common.language': 'Language', 'common.logout': 'Sign out', 'common.demo': 'Demo mode', 'safety.title': 'Your safety comes first', 'safety.copy': 'If you or someone else is in immediate danger, call 112. For women’s support, call 181.',
  'chat.title': 'Ask NyayaSathi', 'chat.placeholder': 'Describe what happened. Do not include Aadhaar, bank PINs or passwords.', 'chat.send': 'Send question',
  disclaimer: 'NyayaSathi provides legal information, not legal advice. Laws and procedures vary by state and facts. A qualified advocate should review important decisions.'
};

const partial: Partial<Record<LanguageCode, Partial<Record<Key, string>>>> = {
  hi: { 'nav.home': 'होम', 'nav.chat': 'कानूनी सहायक', 'nav.documents': 'दस्तावेज़', 'nav.matters': 'मेरे मामले', 'nav.lawyers': 'वकील खोजें', 'nav.learn': 'जानें', 'nav.profile': 'प्रोफ़ाइल और गोपनीयता', 'common.language': 'भाषा', 'chat.title': 'न्यायसाथी से पूछें', 'chat.send': 'सवाल भेजें' },
  bn: { 'nav.home': 'হোম', 'nav.chat': 'আইনি সহায়ক', 'nav.documents': 'নথি', 'nav.matters': 'আমার বিষয়', 'nav.lawyers': 'আইনজীবী খুঁজুন', 'nav.learn': 'শিখুন', 'common.language': 'ভাষা', 'chat.send': 'প্রশ্ন পাঠান' },
  te: { 'nav.home': 'హోమ్', 'nav.chat': 'న్యాయ సహాయకుడు', 'nav.documents': 'పత్రాలు', 'nav.matters': 'నా విషయాలు', 'nav.lawyers': 'న్యాయవాదిని కనుగొనండి', 'nav.learn': 'నేర్చుకోండి', 'common.language': 'భాష' },
  mr: { 'nav.home': 'होम', 'nav.chat': 'कायदेशीर सहाय्यक', 'nav.documents': 'कागदपत्रे', 'nav.matters': 'माझी प्रकरणे', 'nav.lawyers': 'वकील शोधा', 'nav.learn': 'शिका', 'common.language': 'भाषा' },
  ta: { 'nav.home': 'முகப்பு', 'nav.chat': 'சட்ட உதவியாளர்', 'nav.documents': 'ஆவணங்கள்', 'nav.matters': 'என் வழக்குகள்', 'nav.lawyers': 'வழக்கறிஞரைத் தேடுங்கள்', 'nav.learn': 'கற்றல்', 'common.language': 'மொழி' },
  gu: { 'nav.home': 'હોમ', 'nav.chat': 'કાનૂની સહાયક', 'nav.documents': 'દસ્તાવેજો', 'nav.matters': 'મારી બાબતો', 'nav.lawyers': 'વકીલ શોધો', 'nav.learn': 'શીખો', 'common.language': 'ભાષા' },
  kn: { 'nav.home': 'ಮುಖಪುಟ', 'nav.chat': 'ಕಾನೂನು ಸಹಾಯಕ', 'nav.documents': 'ದಾಖಲೆಗಳು', 'nav.matters': 'ನನ್ನ ವಿಷಯಗಳು', 'nav.lawyers': 'ವಕೀಲರನ್ನು ಹುಡುಕಿ', 'nav.learn': 'ಕಲಿಯಿರಿ', 'common.language': 'ಭಾಷೆ' },
  ml: { 'nav.home': 'ഹോം', 'nav.chat': 'നിയമ സഹായി', 'nav.documents': 'രേഖകൾ', 'nav.matters': 'എന്റെ വിഷയങ്ങൾ', 'nav.lawyers': 'അഭിഭാഷകനെ കണ്ടെത്തുക', 'nav.learn': 'പഠിക്കുക', 'common.language': 'ഭാഷ' },
  pa: { 'nav.home': 'ਹੋਮ', 'nav.chat': 'ਕਾਨੂੰਨੀ ਸਹਾਇਕ', 'nav.documents': 'ਦਸਤਾਵੇਜ਼', 'nav.matters': 'ਮੇਰੇ ਮਾਮਲੇ', 'nav.lawyers': 'ਵਕੀਲ ਲੱਭੋ', 'nav.learn': 'ਸਿੱਖੋ', 'common.language': 'ਭਾਸ਼ਾ' }
};

interface I18nContextValue { language: LanguageCode; setLanguage: (code: LanguageCode) => void; t: (key: Key) => string; }
const I18nContext = createContext<I18nContextValue | null>(null);

export function I18nProvider({ children }: { children: ReactNode }) {
  const [language, setLanguage] = useState<LanguageCode>(() => (localStorage.getItem('nyaya-language') as LanguageCode) || 'en');
  useEffect(() => { localStorage.setItem('nyaya-language', language); document.documentElement.lang = `${language}-IN`; }, [language]);
  const value = useMemo(() => ({ language, setLanguage, t: (key: Key) => partial[language]?.[key] || english[key] }), [language]);
  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n() {
  const context = useContext(I18nContext);
  if (!context) throw new Error('useI18n must be used inside I18nProvider');
  return context;
}
