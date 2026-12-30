import { useState } from 'react';
import { ChevronDown } from 'lucide-react';

const LEFT_FAQS = [
  {
    id: 'what-is',
    q: 'What is SpendWise?',
    a: 'SpendWise is a full-stack personal expense management and analytics web application built with React, Spring Boot, and MariaDB. It helps you record income and expenses in INR (₹), organize categories, monitor monthly budgets, analyze trends, and export CSV reports.',
  },
  {
    id: 'registration',
    q: 'Is registration required?',
    a: 'No registration is needed to explore the interface. You can click "Try Live Demo" to launch a temporary isolated demo workspace immediately, or create a free account when you want to keep your own financial records across sessions.',
  },
  {
    id: 'demo-work',
    q: 'How does the interactive demo work?',
    a: 'Starting a demo creates a dedicated, temporary demo account backed by the real database and populated with synthetic 6-month sample transactions and budgets. Your changes stay isolated from other visitors and you can reset the sample data anytime from the demo banner.',
  },
  {
    id: 'export',
    q: 'Can I export transactions?',
    a: 'Yes. Both the Transactions and Reports pages let you download filtered UTF-8 CSV exports generated server-side, with leading formula characters neutralized to protect against spreadsheet formula injection. PDF export is not currently implemented.',
  },
];

const RIGHT_FAQS = [
  {
    id: 'budgets',
    q: 'Can I create monthly budgets?',
    a: 'Yes. You can create, edit, and delete monthly budgets for any active expense category, configure your warning alert threshold percentage in Settings, and copy budgets from one month to another without manually re-entering every limit.',
  },
  {
    id: 'bank-connect',
    q: 'Does SpendWise connect to my bank?',
    a: 'No. SpendWise is strictly a manual, privacy-first expense tracker. It never asks for bank credentials, UPI PINs, or third-party aggregator access—every entry is recorded and owned directly by you.',
  },
  {
    id: 'currency',
    q: 'Is currency conversion supported?',
    a: 'No. All ledger amounts are stored and displayed strictly in Indian Rupees (INR / ₹) using exact two-decimal BigDecimal arithmetic. Currency conversion is not supported, so stored amounts are never misleadingly relabeled into another currency.',
  },
  {
    id: 'demo-data',
    q: 'What happens to demo data?',
    a: 'Demo accounts are temporary and isolated per visitor. When your demo session expires or you reset demo data, your demo edits are discarded or replaced with the baseline synthetic dataset. Scheduled backend cleanup removes expired demo records automatically.',
  },
];

function FaqAccordionItem({ item, isOpen, onToggle }) {
  const panelId = `faq-panel-${item.id}`;
  const buttonId = `faq-btn-${item.id}`;

  return (
    <div className={`faq-item ${isOpen ? 'faq-item--open' : ''}`}>
      <h3 style={{ margin: 0 }}>
        <button
          id={buttonId}
          type="button"
          className="faq-trigger"
          aria-expanded={isOpen}
          aria-controls={panelId}
          onClick={() => onToggle(item.id)}
        >
          <span>{item.q}</span>
          <ChevronDown size={18} className="faq-chevron" aria-hidden="true" />
        </button>
      </h3>
      <div
        id={panelId}
        role="region"
        aria-labelledby={buttonId}
        className="faq-collapse"
      >
        <div className="faq-collapse-inner">
          <p className="faq-answer">{item.a}</p>
        </div>
      </div>
    </div>
  );
}

export function FaqSection() {
  const [openId, setOpenId] = useState('what-is');

  const handleToggle = (id) => {
    setOpenId((prev) => (prev === id ? null : id));
  };

  return (
    <div className="faq-grid" data-reveal>
      <div className="faq-col">
        {LEFT_FAQS.map((item) => (
          <FaqAccordionItem
            key={item.id}
            item={item}
            isOpen={openId === item.id}
            onToggle={handleToggle}
          />
        ))}
      </div>
      <div className="faq-col">
        {RIGHT_FAQS.map((item) => (
          <FaqAccordionItem
            key={item.id}
            item={item}
            isOpen={openId === item.id}
            onToggle={handleToggle}
          />
        ))}
      </div>
    </div>
  );
}

export default FaqSection;
