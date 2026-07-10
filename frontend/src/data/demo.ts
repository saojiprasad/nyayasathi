import type { Appointment, AuditEvent, ChatMessage, Lawyer, LearningResource, LegalDocument, LegalMatter, ReviewItem, User } from '../types';

export const demoUsers: Record<'citizen' | 'lawyer' | 'admin', User> = {
  citizen: { id: 'usr-101', name: 'Aarav Sharma', phone: '+91 ••••• 2418', email: 'aarav@example.in', role: 'citizen', language: 'en', state: 'Delhi' },
  lawyer: { id: 'law-204', name: 'Adv. Meera Iyer', phone: '+91 ••••• 6104', email: 'meera@example.in', role: 'lawyer', language: 'en', state: 'Karnataka' },
  admin: { id: 'adm-001', name: 'Nandini Rao', phone: '+91 ••••• 8870', email: 'nandini@nyayasathi.in', role: 'admin', language: 'en', state: 'Maharashtra' }
};

export const demoMatters: LegalMatter[] = [
  { id: 'MAT-2048', title: 'Rental security deposit', type: 'Housing & property', stage: 'Notice sent', status: 'Needs action', nextAction: 'Review landlord response', dueDate: '2026-07-05', lawyer: 'Adv. Meera Iyer', reference: 'NS/MAT/2048' },
  { id: 'MAT-1982', title: 'Delayed salary payment', type: 'Employment', stage: 'Evidence collection', status: 'Active', nextAction: 'Upload April payslip', dueDate: '2026-07-09', reference: 'NS/MAT/1982' },
  { id: 'MAT-1744', title: 'Faulty appliance refund', type: 'Consumer rights', stage: 'Closed', status: 'Resolved', nextAction: 'No action needed', reference: 'NS/MAT/1744' }
];

export const demoDocuments: LegalDocument[] = [
  { id: 'DOC-809', name: 'Security deposit demand notice', template: 'Legal notice', updatedAt: '30 Jun 2026', status: 'Ready', pages: 2 },
  { id: 'DOC-793', name: 'Salary grievance letter', template: 'Formal complaint', updatedAt: '27 Jun 2026', status: 'Draft', pages: 1 },
  { id: 'DOC-680', name: 'Consumer commission filing', template: 'Consumer complaint', updatedAt: '12 May 2026', status: 'Sent', pages: 5 }
];

export const demoLawyers: Lawyer[] = [
  { id: 'law-204', name: 'Adv. Meera Iyer', specialisations: ['Property', 'Consumer'], languages: ['English', 'Hindi', 'Kannada'], city: 'Bengaluru', state: 'Karnataka', experience: 11, rating: 4.9, reviews: 128, consultationFee: 799, availability: 'Today, 6:30 PM', verified: true, bio: 'Independent advocate focused on practical, plain-language advice for individuals and small businesses.' },
  { id: 'law-316', name: 'Adv. Kabir Malhotra', specialisations: ['Employment', 'Civil'], languages: ['English', 'Hindi', 'Punjabi'], city: 'New Delhi', state: 'Delhi', experience: 8, rating: 4.8, reviews: 94, consultationFee: 649, availability: 'Tomorrow, 10:00 AM', verified: true, bio: 'Employment and civil disputes practitioner with experience before Delhi district courts.' },
  { id: 'law-421', name: 'Adv. Farah Sheikh', specialisations: ['Family', 'Women’s rights'], languages: ['English', 'Hindi', 'Marathi', 'Urdu'], city: 'Mumbai', state: 'Maharashtra', experience: 13, rating: 4.9, reviews: 173, consultationFee: 899, availability: 'Tomorrow, 4:00 PM', verified: true, bio: 'Family law counsel and trained mediator offering trauma-informed consultations.' },
  { id: 'law-522', name: 'Adv. Arjun Reddy', specialisations: ['Consumer', 'Cybercrime'], languages: ['English', 'Telugu', 'Tamil'], city: 'Hyderabad', state: 'Telangana', experience: 7, rating: 4.7, reviews: 61, consultationFee: 549, availability: '3 Jul, 11:30 AM', verified: true, bio: 'Consumer and technology disputes lawyer helping clients document and escalate complaints.' }
];

export const demoAppointments: Appointment[] = [
  { id: 'APT-901', client: 'Riya Sen', lawyer: 'Adv. Meera Iyer', topic: 'Tenant eviction notice', date: '2026-07-01', time: '11:30 AM', mode: 'Video', status: 'Upcoming', fee: 799 },
  { id: 'APT-902', client: 'Aarav Sharma', lawyer: 'Adv. Meera Iyer', topic: 'Security deposit recovery', date: '2026-07-01', time: '6:30 PM', mode: 'Phone', status: 'Upcoming', fee: 799 },
  { id: 'APT-896', client: 'Nikhil Jain', lawyer: 'Adv. Meera Iyer', topic: 'Defective vehicle complaint', date: '2026-06-30', time: '4:00 PM', mode: 'Video', status: 'Completed', fee: 799 },
  { id: 'APT-905', client: 'Sana Ali', lawyer: 'Adv. Meera Iyer', topic: 'Co-owner property dispute', date: '2026-07-03', time: '10:00 AM', mode: 'In person', status: 'Pending', fee: 999 }
];

export const demoResources: LearningResource[] = [
  { id: 'LRN-1', title: 'Your rights as a tenant', category: 'Housing', description: 'Deposits, rent increases, repairs and eviction notices explained simply.', duration: '8 min', level: 'Essential', language: 'English', progress: 65 },
  { id: 'LRN-2', title: 'File a consumer complaint', category: 'Consumer', description: 'A step-by-step path from seller complaint to e-Daakhil.', duration: '12 min', level: 'Beginner', language: 'English' },
  { id: 'LRN-3', title: 'Workplace pay and leave', category: 'Employment', description: 'Understand wage, leave and workplace grievance basics.', duration: '10 min', level: 'Essential', language: 'English' },
  { id: 'LRN-4', title: 'Digital arrest scams', category: 'Cyber safety', description: 'Recognise impersonation, preserve evidence and report fraud safely.', duration: '6 min', level: 'Essential', language: 'English' },
  { id: 'LRN-5', title: 'How courts in India work', category: 'Legal basics', description: 'A visual guide to courts, tribunals and common case stages.', duration: '15 min', level: 'Detailed', language: 'English' },
  { id: 'LRN-6', title: 'Domestic violence support', category: 'Safety', description: 'Protection orders, residence rights and confidential support options.', duration: '7 min', level: 'Essential', language: 'English' }
];

export const demoReviewQueue: ReviewItem[] = [
  { id: 'REV-104', title: 'AI answer: limitation period for refund', user: 'A. Sharma', category: 'Consumer', urgency: 'High', submittedAt: '18 min ago', aiSummary: 'Answer cites the Consumer Protection Act but needs a jurisdiction-specific limitation caveat.' },
  { id: 'REV-103', title: 'Draft: mutual consent divorce petition', user: 'Anonymous', category: 'Family', urgency: 'High', submittedAt: '34 min ago', aiSummary: 'Sensitive family-law draft requires a human check before export.' },
  { id: 'REV-099', title: 'AI answer: notice period deduction', user: 'R. Das', category: 'Employment', urgency: 'Medium', submittedAt: '1 hr ago', aiSummary: 'Answer should distinguish contract terms from applicable Shops and Establishments law.' },
  { id: 'REV-095', title: 'Translated answer: tenant repair rights', user: 'P. Nair', category: 'Property', urgency: 'Low', submittedAt: '2 hrs ago', aiSummary: 'Malayalam translation needs terminology and citation review.' }
];

export const demoAuditEvents: AuditEvent[] = [
  { id: 'AUD-8812', actor: 'admin:nandini', action: 'Approved lawyer verification', resource: 'lawyer/L-882', at: '2026-07-01 10:42 IST', ip: '10.24.•••.18', result: 'Success' },
  { id: 'AUD-8811', actor: 'system:moderation', action: 'Escalated unsafe response', resource: 'chat/C-10291', at: '2026-07-01 10:36 IST', ip: 'service', result: 'Review' },
  { id: 'AUD-8809', actor: 'admin:vikram', action: 'Published knowledge article', resource: 'kb/tenant-deposit-v4', at: '2026-07-01 10:14 IST', ip: '10.24.•••.41', result: 'Success' },
  { id: 'AUD-8803', actor: 'unknown', action: 'Failed admin sign-in', resource: 'auth/admin', at: '2026-07-01 09:52 IST', ip: '103.•••.14.8', result: 'Blocked' }
];

export const starterChat: ChatMessage[] = [
  { id: 'msg-1', sender: 'assistant', text: 'Namaste! I can help you understand legal information, organise your facts and prepare next steps. What happened, and in which state or Union Territory?', createdAt: '10:08 AM', confidence: 0.98, safety: 'standard', followUps: ['My landlord has not returned my deposit', 'I did not receive my salary', 'I want to report an online scam'] }
];

export const sampleAnswer: ChatMessage = {
  id: 'msg-demo-answer',
  sender: 'assistant',
  text: 'Based on what you shared, first send your landlord a written demand that lists the amount, move-out date and a reasonable deadline (often 7–15 days). Keep your rent agreement, payment records, move-out photos and every message. If payment is still withheld, your options may include mediation, a civil recovery claim, or the rent authority available under your state’s law. The correct forum and deadlines depend on your state and agreement.',
  createdAt: 'Now',
  confidence: 0.82,
  safety: 'standard',
  citations: [
    { id: 'cit-1', title: 'Model Tenancy Act, 2021', source: 'Ministry of Housing and Urban Affairs', section: 'Sections 11 and 24', url: 'https://mohua.gov.in', verifiedAt: '18 June 2026' },
    { id: 'cit-2', title: 'Indian Contract Act, 1872', source: 'India Code', section: 'Sections 73–74', url: 'https://www.indiacode.nic.in', verifiedAt: '20 June 2026' }
  ],
  followUps: ['Draft a demand notice', 'Find the forum in my state', 'What evidence should I save?'],
  disclaimer: 'Legal information, not legal advice. Rules and deadlines depend on your facts and state. Consider a qualified advocate before taking an important step.'
};
