import { Link } from 'react-router-dom';
import { Compass } from 'lucide-react';
import { EmptyState } from '../components/ui';

export default function NotFound() {
  return <EmptyState icon={Compass} title="Page not found" action={<Link to="/" className="btn btn-primary">Back to the match</Link>}>That page does not exist.</EmptyState>;
}
