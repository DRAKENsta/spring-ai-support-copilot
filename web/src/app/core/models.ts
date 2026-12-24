export interface Citation {
  documentId: string;
  title: string;
  chunkId: string;
  chunkIndex: number;
  score: number;
  excerpt: string;
}

export interface QaResponse {
  answer: string;
  refused: boolean;
  refusalReason?: string;
  citations: Citation[];
  cached: boolean;
  retrievalContextHash: string;
}

export interface TriageResponse {
  category: string;
  priority: string;
  sentiment: string;
  suggestedTeam: string;
  draftedReply: string;
  fallbackUsed: boolean;
  citations: Citation[];
}

export interface DocumentResponse {
  id: string;
  tenantId: string;
  product: string;
  title: string;
  sourceFilename: string;
  status: string;
  currentVersion: number;
  createdAt: string;
  updatedAt: string;
}

export interface IngestAcceptedResponse {
  documentId: string;
  jobId: string;
  version: number;
  status: string;
}

export interface JobResponse {
  id: string;
  documentId: string;
  status: string;
  attemptCount: number;
  errorMessage?: string;
  createdAt: string;
  completedAt?: string;
}

export interface MeResponse {
  subject: string;
  username: string;
  tenantId: string;
  roles: string[];
  authMethod: string;
}

export interface ChatTurn {
  role: 'user' | 'assistant';
  text: string;
  citations?: Citation[];
  refused?: boolean;
  cached?: boolean;
}
