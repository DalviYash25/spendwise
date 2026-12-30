import {
  Award,
  Book,
  Briefcase,
  Car,
  Coffee,
  CreditCard,
  Film,
  Gift,
  GraduationCap,
  HeartPulse,
  Home,
  Laptop,
  Plane,
  PlusCircle,
  Repeat,
  Shield,
  ShoppingBag,
  ShoppingCart,
  Smartphone,
  Tag,
  TrendingUp,
  Utensils,
  Zap,
} from 'lucide-react';

const ICON_MAP = {
  utensils: Utensils,
  'shopping-cart': ShoppingCart,
  home: Home,
  car: Car,
  zap: Zap,
  'heart-pulse': HeartPulse,
  'shopping-bag': ShoppingBag,
  film: Film,
  'graduation-cap': GraduationCap,
  briefcase: Briefcase,
  laptop: Laptop,
  'trending-up': TrendingUp,
  'plus-circle': PlusCircle,
  repeat: Repeat,
  coffee: Coffee,
  plane: Plane,
  'credit-card': CreditCard,
  gift: Gift,
  award: Award,
  shield: Shield,
  book: Book,
  smartphone: Smartphone,
  tag: Tag,
};

export function CategoryIcon({ name, size = 16 }) {
  const Icon = ICON_MAP[name] || Tag;
  return <Icon size={size} aria-hidden="true" />;
}

export default CategoryIcon;
