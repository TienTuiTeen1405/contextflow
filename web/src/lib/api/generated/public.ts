export interface paths {
  "/api/v1/ai/chat-requests": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Accept a chat request without provider dispatch in the HTTP transaction */
    post: operations["createChatRequest"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/ai/requests/{requestId}/events": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["readChatEvents"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/ai/requests/{requestId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getChatRequestStatus"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/ai/requests/{requestId}/cancel": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["cancelChatRequest"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/me/usage-summary": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Aggregate monthly usage counters, quota, project/task breakdown and recent provider call records */
    get: operations["getUsageSummary"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/me": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getCurrentProfile"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch: operations["patchCurrentProfile"];
    trace?: never;
  };
  "/api/v1/me/personal-intelligence": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getPersonalIntelligence"];
    put: operations["updatePersonalIntelligence"];
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/me/personal-skills": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["createPersonalSkill"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/me/personal-skills/{skillId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    delete: operations["deletePersonalSkill"];
    options?: never;
    head?: never;
    patch: operations["patchPersonalSkill"];
    trace?: never;
  };
  "/api/v1/me/credential": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getUserCredential"];
    put: operations["upsertUserCredential"];
    post?: never;
    delete: operations["deleteUserCredential"];
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/me/credential/verify": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["verifyUserCredential"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/me/privacy-acknowledgements": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["acknowledgePrivacyDisclosure"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["listProjects"];
    put?: never;
    post: operations["createProject"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getProject"];
    put?: never;
    post?: never;
    delete: operations["deleteProject"];
    options?: never;
    head?: never;
    patch: operations["patchProject"];
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-preview": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getProjectDeletionPreview"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/deletion-sessions": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["startMainStageDeletionSession"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/deletion-sessions": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["startConversationDeletionSession"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getDeletionSession"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/retry": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["retryDeletionStageCondensation"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["confirmDeletionStageKnowledge"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/stages/{stageId}/skip": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["skipDeletionStage"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/cancel": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["cancelDeletionSession"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/deletion-sessions/{sessionId}/execute": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["executeDeletionSession"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/intelligence": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getProjectIntelligence"];
    put: operations["updateProjectIntelligence"];
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/rules": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["createProjectRule"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/rules/{ruleId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    delete: operations["deleteProjectRule"];
    options?: never;
    head?: never;
    patch: operations["patchProjectRule"];
    trace?: never;
  };
  "/api/v1/projects/{projectId}/skills": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post: operations["createProjectSkill"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/skills/{skillId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    delete: operations["deleteProjectSkill"];
    options?: never;
    head?: never;
    patch: operations["patchProjectSkill"];
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["listConversations"];
    put?: never;
    post: operations["createConversation"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch: operations["patchConversation"];
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/outline": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getConversationOutline"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/stages/{stageId}/turns": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["listMainStageTurns"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/stages/{stageId}/context-indicator": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getStageContextIndicator"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{convId}/stages/{stageId}/context-indicator": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get: operations["getConversationStageContextIndicator"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/sot-decisions": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** List Source of Truth decisions in a project */
    get: operations["listSotDecisions"];
    put?: never;
    /** Confirm and create a new Source of Truth decision */
    post: operations["createSotDecision"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/supersede": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Supersede an ACTIVE Source of Truth decision with a new ACTIVE decision */
    post: operations["supersedeSotDecision"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/sot-decisions/{decisionId}/revoke": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Revoke an ACTIVE Source of Truth decision */
    post: operations["revokeSotDecision"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/knowledge-items": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** List active Project Knowledge Base items */
    get: operations["listKnowledgeItems"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/knowledge-items/{itemId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Get Knowledge Item details and embedding indexing status */
    get: operations["getKnowledgeItem"];
    put?: never;
    post?: never;
    /** Soft-delete a Project Knowledge Base item and exclude from RAG */
    delete: operations["deleteKnowledgeItem"];
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/quotes/{quoteRefId}/promote": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Promote a saved quote snapshot verbatim into an independent Project KB item */
    post: operations["promoteQuote"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/context-box": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** List navigation items in a Project Context Box */
    get: operations["listContextBoxItems"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/search": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Command Palette keyword search across active entities in a Project */
    get: operations["searchProjectWorkspace"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{convId}/main-reference-candidates": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** List available Main Stages, Chapters, and Main Turns for @Main reference selection */
    get: operations["listMainReferenceCandidates"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/sources/{sourceKind}/{sourceId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Load verbatim source content and revision for Dual-Pane and Quote creation */
    get: operations["getDualPaneSource"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/turns": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Read committed Main turns within a conversation */
    get: operations["listConversationStageTurns"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/rollover": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Continue in a new Main Stage with an independent epoch */
    post: operations["rolloverStage"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/macro-fork": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Fork a parallel Main Stage from the selected source */
    post: operations["macroForkStage"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/sub-branches": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Create a branch anchored to a Main turn */
    post: operations["createSubBranch"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    /** Delete a branch and purge its continuity data */
    delete: operations["deleteSubBranch"];
    options?: never;
    head?: never;
    /** Rename, archive or restore a branch */
    patch: operations["updateSubBranch"];
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}/turns": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Read a branch page with its Main anchor */
    get: operations["listSubBranchTurns"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}/turns/{turnId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    /** Delete a turn and replace its branch epoch */
    delete: operations["deleteBranchTurn"];
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/retroactive-branch/preview": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Validate the selected Main turns and fingerprint the source */
    post: operations["previewRetroactiveBranch"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/retroactive-branch": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Move the previewed turns and replace both routes' continuity atomically */
    post: operations["applyRetroactiveBranch"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}/merge-selection": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Save selected branch turns to project knowledge */
    post: operations["mergeBranchSelection"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}/condense": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Generate a branch note draft using a Platform credential */
    post: operations["condenseBranch"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}/condense/{jobId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Read the selected sources and review the draft */
    get: operations["getCondenseDraft"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/sub-branches/{branchId}/condense/{jobId}/confirm": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Save the reviewed note to project knowledge */
    post: operations["confirmCondenseDraft"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/jobs/{jobId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Read the status and review data for a workspace job */
    get: operations["readWorkspaceJob"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/chapters": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Group consecutive Main turns into a chapter */
    post: operations["createChapter"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/chapters/{chapterId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    /** Rename, adjust, split or merge a chapter */
    patch: operations["editChapter"];
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/chapters/detect-topics": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Propose chapter boundaries for review */
    post: operations["detectChapterTopics"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/chapters/{chapterId}/summaries/generate": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Generate a draft chapter summary */
    post: operations["generateChapterSummary"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/chapters/{chapterId}/summaries/{summaryId}/approve": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    /** Approve the summary or save a user-edited version */
    put: operations["approveChapterSummary"];
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/exports": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /** Generate an export file of the current user's data */
    post: operations["createExport"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/exports/{exportId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Get the status and file metadata of an export */
    get: operations["getExport"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/exports/{exportId}/download": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Download a completed export file as an attachment */
    get: operations["downloadExport"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/users": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** Search and paginate user accounts for admin management */
    get: operations["listAdminUsers"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/users/{userId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    /** Update a user account's role or active status */
    patch: operations["patchAdminUser"];
    trace?: never;
  };
  "/api/v1/admin/platform-credential": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * Get platform credential metadata
     * @description Requires ADMIN role. Returns masked metadata only; never returns the raw API key.
     */
    get: operations["getAdminPlatformCredential"];
    /**
     * Configure or rotate the platform credential
     * @description Requires ADMIN role. The API key is write-only and is never returned.
     */
    put: operations["upsertAdminPlatformCredential"];
    post?: never;
    /**
     * Remove the active platform credential
     * @description Requires ADMIN role. Removes the active credential and clears encrypted secret material.
     */
    delete: operations["deleteAdminPlatformCredential"];
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/platform-credential/verify": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /**
     * Verify a platform API key without persisting it
     * @description Requires ADMIN role. The submitted API key is write-only and is not persisted by this operation.
     */
    post: operations["verifyAdminPlatformCredential"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/task-models": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * Get task model registry
     * @description Requires ADMIN role. Returns configured primary and fallback models for all registered task types.
     */
    get: operations["getAdminTaskModels"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/task-models/{taskType}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    /**
     * Update task model configuration
     * @description Requires ADMIN role. Updates the primary and fallback models for a registered task type.
     */
    put: operations["updateAdminTaskModel"];
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/encryption/rotate-kek": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /**
     * Queue asynchronous credential KEK rotation
     * @description Requires ADMIN role. Queues a CREDENTIAL_KEK_ROTATION ai_jobs task (or returns the currently active job idempotently) to rewrap credential data encryption keys using the configured current KEK.
     */
    post: operations["rotateAdminCredentialKek"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/encryption/rotate-kek/{jobId}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * Get KEK rotation job status
     * @description Requires ADMIN role. Returns the current state and result counts of a CREDENTIAL_KEK_ROTATION job.
     */
    get: operations["getAdminCredentialKekRotationJob"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/settings": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * List platform and context settings
     * @description Requires ADMIN role. Returns supported platform_settings keys merged with system defaults.
     */
    get: operations["getAdminPlatformSettings"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/settings/{key}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    /**
     * Update a platform setting
     * @description Requires ADMIN role. Validates and upserts one of the supported platform_settings keys.
     */
    put: operations["updateAdminPlatformSetting"];
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/quota-limits": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * List usage quota limits
     * @description Requires ADMIN role. Lists configured quota limits across GLOBAL_DEFAULT, USER, and PROJECT scopes.
     */
    get: operations["listAdminQuotaLimits"];
    /**
     * Upsert a usage quota limit
     * @description Requires ADMIN role. Creates or updates quota limits for GLOBAL_DEFAULT, USER, or PROJECT scope.
     */
    put: operations["upsertAdminQuotaLimit"];
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/quota-limits/{id}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    post?: never;
    /**
     * Delete a usage quota limit
     * @description Requires ADMIN role. Removes a configured quota limit row by ID.
     */
    delete: operations["deleteAdminQuotaLimit"];
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/jobs": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * List background AI jobs
     * @description Requires ADMIN role. Lists and filters ai_jobs rows with pagination.
     */
    get: operations["listAdminAiJobs"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/embedding-outbox": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * List embedding outbox items
     * @description Requires ADMIN role. Lists and filters embedding_outbox rows with pagination.
     */
    get: operations["listAdminEmbeddingOutbox"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/embedding-outbox/resume": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /**
     * Resume blocked embedding outbox items
     * @description Requires ADMIN role. Resets CONFIGURATION_BLOCKED and HARD_QUOTA_BLOCKED outbox entries back to PENDING.
     */
    post: operations["resumeAdminEmbeddingOutbox"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/templates": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /** List active intelligence templates for copy-on-create */
    get: operations["listTemplates"];
    put?: never;
    post?: never;
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/templates": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * List intelligence templates (Admin)
     * @description Requires ADMIN role.
     */
    get: operations["listAdminTemplates"];
    put?: never;
    /**
     * Create intelligence template
     * @description Requires ADMIN role. PROJECT_RULE requires defaultEnforcementLevel.
     */
    post: operations["createAdminTemplate"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/templates/{id}": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * Get intelligence template by ID
     * @description Requires ADMIN role.
     */
    get: operations["getAdminTemplate"];
    put?: never;
    post?: never;
    /**
     * Delete intelligence template
     * @description Requires ADMIN role. Deleting a template keeps existing user or project copies intact.
     */
    delete: operations["deleteAdminTemplate"];
    options?: never;
    head?: never;
    /**
     * Update intelligence template
     * @description Requires ADMIN role. Updating a template does not modify existing user or project copies.
     */
    patch: operations["patchAdminTemplate"];
    trace?: never;
  };
  "/api/v1/admin/prompt-templates": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    /**
     * List AI prompt templates (Admin)
     * @description Requires ADMIN role.
     */
    get: operations["listAdminPromptTemplates"];
    put?: never;
    /**
     * Create a new prompt template version
     * @description Requires ADMIN role. Auto-increments version per taskType and starts inactive.
     */
    post: operations["createAdminPromptTemplate"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
  "/api/v1/admin/prompt-templates/{id}/activate": {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    get?: never;
    put?: never;
    /**
     * Activate a prompt template version
     * @description Requires ADMIN role. Atomically deactivates any previously active version for the same taskType.
     */
    post: operations["activateAdminPromptTemplate"];
    delete?: never;
    options?: never;
    head?: never;
    patch?: never;
    trace?: never;
  };
}
export type webhooks = Record<string, never>;
export interface components {
  schemas: {
    /** @enum {string} */
    RequestState:
      | "ACCEPTED"
      | "IN_PROGRESS"
      | "COMPLETED"
      | "FAILED"
      | "CANCELLED";
    /** @enum {string} */
    TerminalState: "COMPLETED" | "FAILED" | "CANCELLED";
    /** @enum {string} */
    PrivacyTier: "FREE" | "PAID" | "UNKNOWN";
    /** @enum {string} */
    UsageStatus: "AVAILABLE" | "PARTIAL" | "UNAVAILABLE";
    /** @enum {string} */
    LinkStatus: "AVAILABLE" | "UNAVAILABLE";
    /** @enum {string} */
    QuoteSourceKind:
      | "MAIN_TURN"
      | "SUB_BRANCH_TURN"
      | "KB_ITEM"
      | "SOT_RECORD"
      | "CHAPTER_SUMMARY";
    /** @enum {string} */
    CancelReason:
      | "USER_CANCELLED"
      | "PROJECT_DELETING"
      | "CREDENTIAL_REMOVED"
      | "SOURCE_INVALIDATED";
    /** @enum {string} */
    RetrievalComponent:
      | "VECTOR_SEARCH"
      | "KEYWORD_SEARCH"
      | "SOT_LOOKUP"
      | "ANCESTOR_HISTORY";
    /** @enum {string} */
    DegradedStatus: "PARTIAL" | "UNAVAILABLE";
    /** @enum {string} */
    ErrorCode:
      | "VALIDATION_ERROR"
      | "INVALID_SSE_CURSOR"
      | "UNAUTHENTICATED"
      | "ACCOUNT_DISABLED"
      | "FORBIDDEN"
      | "RESOURCE_NOT_FOUND"
      | "PROJECT_DELETING"
      | "CHAT_SCOPE_LOCKED"
      | "IDEMPOTENCY_KEY_REUSED"
      | "CHAT_REQUEST_IN_PROGRESS"
      | "CONFLICT_STALE_REVISION"
      | "SOURCE_DELETED"
      | "SSE_CURSOR_EXPIRED"
      | "USER_CREDENTIAL_UNAVAILABLE"
      | "DISCLOSURE_REQUIRED"
      | "INVALID_EXPLICIT_REFERENCE"
      | "EXPLICIT_REFERENCE_BUDGET_EXCEEDED"
      | "STAGE_CONTEXT_LIMIT"
      | "BRANCH_CONTEXT_LIMIT"
      | "APP_USAGE_LIMIT_EXCEEDED"
      | "PROVIDER_RATE_LIMITED"
      | "PROVIDER_QUOTA_EXHAUSTED"
      | "PLATFORM_CREDENTIAL_UNAVAILABLE"
      | "PROVIDER_UNAVAILABLE"
      | "WORKER_LEASE_EXPIRED";
    ApiError: {
      code: components["schemas"]["ErrorCode"];
      message: string;
      retryable: boolean;
      /** Format: uuid */
      correlationId: string;
      details?: {
        [key: string]: unknown;
      };
    };
    ErrorEnvelope: {
      error: components["schemas"]["ApiError"];
    };
    TextBlock: {
      /**
       * @description discriminator enum property added by openapi-typescript
       * @enum {string}
       */
      type: "TEXT";
      text: string;
    };
    QuoteRefBlock: {
      /**
       * @description discriminator enum property added by openapi-typescript
       * @enum {string}
       */
      type: "QUOTE_REF";
      quoteRefId: string;
    };
    ContentBlock:
      | components["schemas"]["TextBlock"]
      | components["schemas"]["QuoteRefBlock"];
    Locator: {
      /** Format: int64 */
      charStart: number;
      /** Format: int64 */
      charEnd: number;
      prefixAnchor: string;
      suffixAnchor: string;
    };
    QuoteInput: {
      quoteRefId: string;
      sourceKind: components["schemas"]["QuoteSourceKind"];
      /** Format: uuid */
      sourceId: string;
      sourceRevision: string;
      locator: components["schemas"]["Locator"];
      contentHashSha256Hex: string;
      snapshotText: string;
    };
    StageReference: {
      /**
       * @description discriminator enum property added by openapi-typescript
       * @enum {string}
       */
      granularity: "STAGE";
      /** Format: uuid */
      targetStageId: string;
      targetChapterId?: null;
      targetTurnId?: null;
    };
    ChapterReference: {
      /**
       * @description discriminator enum property added by openapi-typescript
       * @enum {string}
       */
      granularity: "CHAPTER";
      /** Format: uuid */
      targetStageId: string;
      /** Format: uuid */
      targetChapterId: string;
      targetTurnId?: null;
    };
    TurnReference: {
      /**
       * @description discriminator enum property added by openapi-typescript
       * @enum {string}
       */
      granularity: "TURN";
      /** Format: uuid */
      targetStageId: string;
      targetChapterId?: null;
      /** Format: uuid */
      targetTurnId: string;
    };
    MainReference:
      | components["schemas"]["StageReference"]
      | components["schemas"]["ChapterReference"]
      | components["schemas"]["TurnReference"];
    ChatInput: {
      /** Format: uuid */
      projectId: string;
      /** Format: uuid */
      conversationId: string;
      /** Format: uuid */
      mainStageId: string;
      subBranchId?: string | null;
      userContentBlocks: components["schemas"]["ContentBlock"][];
      /** @default [] */
      quotes: components["schemas"]["QuoteInput"][];
      /** @default [] */
      mainReferences: components["schemas"]["MainReference"][];
    };
    ChatAccepted: {
      /** Format: uuid */
      requestId: string;
      /** Format: uuid */
      correlationId: string;
      status: components["schemas"]["RequestState"];
      effectivePrivacyTierPlanned?: components["schemas"]["PrivacyTier"];
      eventsUrl: string;
      statusUrl: string;
      cancelUrl: string;
      /** Format: date-time */
      createdAt: string;
    };
    RequestStatus: {
      /** Format: uuid */
      requestId: string;
      status: components["schemas"]["RequestState"];
      turnId: string | null;
      /** Format: int64 */
      lastEventId: number;
      errorCode: components["schemas"]["ErrorCode"] | null;
      /** Format: date-time */
      createdAt: string;
      finishedAt: string | null;
    };
    CancelResult: {
      /** Format: uuid */
      requestId: string;
      status: components["schemas"]["TerminalState"];
      alreadyTerminal: boolean;
    };
    QuoteSaved: {
      /** Format: uuid */
      quoteRefId: string;
      sourceKind: components["schemas"]["QuoteSourceKind"];
      /** Format: uuid */
      sourceId: string;
      sourceRevision: string;
      locator: components["schemas"]["Locator"];
      contentHashSha256Hex: string;
      snapshotText: string;
      linkStatus: components["schemas"]["LinkStatus"];
      excludeFromAutoKb: boolean;
    };
    Turn: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId?: string;
      /** Format: uuid */
      conversationId?: string;
      /** Format: uuid */
      mainStageId: string;
      subBranchId: string | null;
      chapterId?: string | null;
      /** Format: int64 */
      sequenceNo: number;
      /** Format: int64 */
      sourceRevision: number;
      userContentBlocks: components["schemas"]["ContentBlock"][];
      quotes: components["schemas"]["QuoteSaved"][];
      subBranchCount: number;
      mainReferences: components["schemas"]["MainReference"][];
      assistantText: string;
      /** Format: date-time */
      createdAt: string;
    };
    Turns: {
      items: components["schemas"]["Turn"][];
      nextAfterSequence: number | null;
      hasMore: boolean;
    };
    PublicUsage: {
      totalInputTokens: number | null;
      totalOutputTokens: number | null;
      totalThoughtTokens: number | null;
      totalCachedTokens: number | null;
      totalTokens: number | null;
    };
    EventAccepted: {
      /** Format: uuid */
      requestId: string;
      /** @constant */
      status: "ACCEPTED";
      /** Format: uuid */
      projectId: string;
      /** Format: uuid */
      mainStageId: string;
      subBranchId: string | null;
    };
    DegradedComponent: {
      component: components["schemas"]["RetrievalComponent"];
      status: components["schemas"]["DegradedStatus"];
      reasonCode: string;
    };
    EventDegraded: {
      /** Format: uuid */
      requestId: string;
      overallStatus: components["schemas"]["DegradedStatus"];
      components: components["schemas"]["DegradedComponent"][];
      userMessage: string;
    };
    EventStarted: {
      /** Format: uuid */
      requestId: string;
      effectivePrivacyTier: components["schemas"]["PrivacyTier"];
      mixedTierWarning: boolean;
      platformTasksInUnpaidTier: string[];
      rolloverSuggested: boolean;
      /** Format: int64 */
      estimatedInputTokens: number;
    };
    EventDelta: {
      /** Format: uuid */
      requestId: string;
      text: string;
    };
    EventCompleted: {
      /** Format: uuid */
      requestId: string;
      /** Format: uuid */
      turnId: string;
      /** Format: int64 */
      sequenceNo: number;
      /** Format: int64 */
      sourceRevision: number;
      finishReason: string | null;
      modelUsed: string;
      effectivePrivacyTier: components["schemas"]["PrivacyTier"];
      usageStatus: components["schemas"]["UsageStatus"];
      usage: components["schemas"]["PublicUsage"];
    };
    EventFailed: {
      /** Format: uuid */
      requestId: string;
      errorCode: components["schemas"]["ErrorCode"];
      message: string;
      retryable: boolean;
      retryAfterSeconds: number | null;
    };
    EventCancelled: {
      /** Format: uuid */
      requestId: string;
      reason: components["schemas"]["CancelReason"];
    };
    OffsetPage: {
      items: unknown[];
      /** Format: int64 */
      page: number;
      /** Format: int64 */
      size: number;
      /** Format: int64 */
      totalElements: number;
      /** Format: int64 */
      totalPages: number;
      hasNext: boolean;
    };
    /** @enum {string} */
    UserRole: "USER" | "ADMIN";
    /** @enum {string} */
    UserStatus: "ACTIVE" | "DISABLED";
    /** @enum {string} */
    ThemePreference: "LIGHT" | "DARK" | "SYSTEM";
    /** @enum {string} */
    ProjectStatus: "ACTIVE" | "ARCHIVED" | "DELETING" | "DELETED";
    /** @enum {string} */
    ProjectWritableStatus: "ACTIVE" | "ARCHIVED";
    /** @enum {string} */
    ConversationStatus: "ACTIVE" | "ARCHIVED" | "LOCKED_READONLY" | "DELETING";
    UserProfile: {
      /** Format: uuid */
      id: string;
      /** Format: email */
      email: string;
      displayName: string;
      role: components["schemas"]["UserRole"];
      status: components["schemas"]["UserStatus"];
      themePreference: components["schemas"]["ThemePreference"];
      hasLocalPassword: boolean;
      personalIntelligenceEnabled: boolean;
    };
    ProfilePatch: {
      displayName?: string;
      themePreference?: components["schemas"]["ThemePreference"];
    };
    SkillView: {
      /** Format: uuid */
      id: string;
      name: string;
      description?: string | null;
      content: string;
      /** Format: int32 */
      priority: number;
      isEnabled: boolean;
    };
    SkillCreateInput: {
      name: string;
      description?: string | null;
      content: string;
      /**
       * Format: int32
       * @default 100
       */
      priority: number;
      /** @default true */
      isEnabled: boolean;
      sourceTemplateId?: string | null;
    };
    SkillPatchInput: {
      name?: string;
      description?: string | null;
      content?: string;
      /** Format: int32 */
      priority?: number;
      isEnabled?: boolean;
    };
    PersonalIntelligenceView: {
      personalIntelligenceEnabled: boolean;
      personalProfileText: string | null;
      personalInstructions: string | null;
      personalSkills: components["schemas"]["SkillView"][];
    };
    ProjectView: {
      /** Format: uuid */
      id: string;
      name: string;
      description?: string | null;
      projectIntelligenceEnabled: boolean;
      status: components["schemas"]["ProjectStatus"];
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    ProjectCreateInput: {
      name: string;
      description?: string | null;
      /** @default [] */
      ruleTemplateIds: string[];
      /** @default [] */
      skillTemplateIds: string[];
    };
    ProjectPatchInput: {
      name?: string;
      description?: string | null;
      status?: components["schemas"]["ProjectWritableStatus"];
      ruleTemplateIds?: string[];
      skillTemplateIds?: string[];
    };
    TitleCreateInput: {
      title: string;
    };
    ConversationPatchInput: {
      title?: string;
      status?: components["schemas"]["ProjectWritableStatus"];
    };
    ConversationView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId: string;
      title: string;
      status: components["schemas"]["ConversationStatus"];
      mainStageId: string | null;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    StageView: {
      /** Format: uuid */
      id: string;
      parentStageId?: string | null;
      /** Format: int32 */
      stageOrder: number;
      title: string;
      /** @enum {string} */
      status: "ACTIVE" | "LOCKED_READONLY" | "DELETION_PREPARING" | "DELETING";
      /** Format: date-time */
      createdAt: string;
    };
    ProjectsPage: {
      items: components["schemas"]["ProjectView"][];
      /** Format: int64 */
      page: number;
      /** Format: int64 */
      size: number;
      /** Format: int64 */
      totalElements: number;
      /** Format: int64 */
      totalPages: number;
      hasNext: boolean;
    };
    ConversationsPage: {
      items: components["schemas"]["ConversationView"][];
      /** Format: int64 */
      page: number;
      /** Format: int64 */
      size: number;
      /** Format: int64 */
      totalElements: number;
      /** Format: int64 */
      totalPages: number;
      hasNext: boolean;
    };
    PersonalIntelligenceUpdateInput: {
      personalIntelligenceEnabled: boolean;
      personalProfileText?: string | null;
      personalInstructions?: string | null;
    };
    /** @enum {string} */
    CredentialStatus: "ACTIVE" | "ROTATED" | "REMOVED" | "REVOKED" | "BLOCKED";
    /** @enum {string} */
    DeclaredTier: "FREE" | "PAID" | "UNKNOWN";
    /** @enum {string} */
    DisclosureScope: "CREDENTIAL_SETUP" | "WORKSPACE_OPERATION";
    /** @enum {string} */
    VerifyErrorCode:
      | "INVALID_API_KEY"
      | "PERMISSION_DENIED"
      | "PROVIDER_UNAVAILABLE";
    UserCredentialStatusView: {
      configured: boolean;
      /** Format: uuid */
      credentialId?: string;
      /** Format: int64 */
      credentialVersion?: number;
      status?: components["schemas"]["CredentialStatus"];
      maskedLabel?: string;
      declaredTier?: components["schemas"]["DeclaredTier"];
      googleCloudProjectRef?: string | null;
      /** Format: date-time */
      verifiedAt?: string;
      disclosureRequired: boolean;
    };
    CredentialVerifyInput: {
      apiKey: string;
    };
    CredentialVerifyView: {
      valid: boolean;
      /** Format: date-time */
      checkedAt: string;
      errorCode: components["schemas"]["VerifyErrorCode"] | null;
      capabilityStatus: string;
    };
    CredentialUpsertInput: {
      apiKey: string;
      declaredTier: components["schemas"]["DeclaredTier"];
      googleCloudProjectRef?: string | null;
      disclosureVersionAcknowledged?: string | null;
    };
    AdminPlatformCredentialVerifyInput: {
      /** Format: password */
      apiKey: string;
    };
    AdminPlatformCredentialUpsertInput: {
      /** Format: password */
      apiKey: string;
      declaredTier: components["schemas"]["DeclaredTier"];
      googleCloudProjectRef?: string | null;
    };
    AdminPlatformCredentialView: {
      /** Format: uuid */
      credentialId?: string;
      /** Format: int64 */
      credentialVersion?: number;
      status?: components["schemas"]["CredentialStatus"];
      maskedLabel?: string;
      declaredTier?: components["schemas"]["DeclaredTier"];
      googleCloudProjectRef?: string | null;
      /** Format: date-time */
      verifiedAt?: string;
      /** Format: date-time */
      createdAt?: string;
      /** Format: date-time */
      updatedAt?: string;
    };
    AdminTaskModelUpdateInput: {
      primaryModel: string;
      fallbackModel?: string | null;
    };
    AdminTaskModelView: {
      /** @enum {string} */
      taskType:
        | "CHAT_MAIN"
        | "CHAT_SUB_BRANCH"
        | "MAIN_STAGE_CONDENSATION"
        | "CONVERSATION_CONDENSATION"
        | "SUB_BRANCH_CHERRY_PICK_CONDENSE"
        | "SUB_BRANCH_CONDENSE_ALL"
        | "CHAPTER_TOPIC_DETECTION"
        | "CHAPTER_SUMMARY_GENERATION"
        | "KB_CHUNK_EMBEDDING"
        | "QUERY_EMBEDDING";
      /** @enum {string} */
      credentialOwnerScope: "USER" | "PLATFORM";
      /** @enum {string} */
      apiInterface: "INTERACTIONS" | "EMBEDDINGS" | "GENERATE_CONTENT";
      primaryModel: string;
      fallbackModel: string | null;
      enabled: boolean;
      updatedByUserId: string | null;
      /** Format: date-time */
      updatedAt: string;
    };
    KekRotationJobView: {
      /** Format: uuid */
      jobId: string;
      jobType: string;
      /** @enum {string} */
      status: "PENDING" | "PROCESSING" | "COMPLETED" | "FAILED";
      targetKekVersion?: string;
      /** Format: int32 */
      total?: number;
      /** Format: int32 */
      rewrapped?: number;
      /** Format: int32 */
      blocked?: number;
      /** Format: int32 */
      skipped?: number;
      errorCode?: string;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
      /** Format: date-time */
      finishedAt?: string;
    };
    AdminPlatformSettingUpdateInput: {
      value: unknown;
      description?: string;
    };
    AdminPlatformSettingView: {
      settingKey: string;
      settingValue: unknown;
      defaultValue: unknown;
      description?: string;
      configured: boolean;
      /** Format: uuid */
      updatedByUserId?: string;
      /** Format: date-time */
      updatedAt?: string;
    };
    /** @enum {string} */
    QuotaScopeType: "GLOBAL_DEFAULT" | "USER" | "PROJECT";
    AdminQuotaLimitUpsertInput: {
      scopeType: components["schemas"]["QuotaScopeType"];
      /** Format: uuid */
      scopeId?: string | null;
      /** Format: int64 */
      maxMonthlyTokens?: number | null;
      /** Format: int32 */
      maxProjectRules?: number | null;
      /** Format: int32 */
      maxProjectSkills?: number | null;
      /** Format: int64 */
      maxStorageBytes?: number | null;
    };
    AdminQuotaLimitView: {
      /** Format: uuid */
      id: string;
      scopeType: components["schemas"]["QuotaScopeType"];
      /** Format: uuid */
      scopeId?: string;
      /** Format: int64 */
      maxMonthlyTokens?: number;
      /** Format: int32 */
      maxProjectRules?: number;
      /** Format: int32 */
      maxProjectSkills?: number;
      /** Format: int64 */
      maxStorageBytes?: number;
      /** Format: uuid */
      updatedByUserId?: string;
      /** Format: date-time */
      updatedAt: string;
    };
    AdminAiJobView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId?: string;
      /** Format: uuid */
      initiatedByUserId?: string;
      /** Format: uuid */
      correlationId: string;
      jobType: string;
      targetScopeType?: string;
      /** Format: uuid */
      targetScopeId?: string;
      status: string;
      resultPayload?: unknown;
      /** Format: int32 */
      attemptNumber: number;
      errorCode?: string;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
      /** Format: date-time */
      finishedAt?: string;
    };
    AdminAiJobsPage: {
      items: components["schemas"]["AdminAiJobView"][];
      /** Format: int32 */
      page: number;
      /** Format: int32 */
      size: number;
      /** Format: int64 */
      totalElements: number;
      /** Format: int32 */
      totalPages: number;
      hasNext: boolean;
    };
    AdminEmbeddingOutboxView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId: string;
      /** Format: uuid */
      knowledgeItemId: string;
      /** Format: uuid */
      chunkId: string;
      /** Format: uuid */
      indexGenerationId: string;
      /** Format: int64 */
      sourceRevision: number;
      status: string;
      errorCategory?: string;
      /** Format: int32 */
      estimatedTokens: number;
      /** Format: int32 */
      attemptCount: number;
      /** Format: date-time */
      nextRetryAt: string;
      lastErrorCode?: string;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    AdminEmbeddingOutboxPage: {
      items: components["schemas"]["AdminEmbeddingOutboxView"][];
      /** Format: int32 */
      page: number;
      /** Format: int32 */
      size: number;
      /** Format: int64 */
      totalElements: number;
      /** Format: int32 */
      totalPages: number;
      hasNext: boolean;
    };
    AdminEmbeddingOutboxResumeInput: {
      /** Format: uuid */
      projectId?: string | null;
      statuses?: ("CONFIGURATION_BLOCKED" | "HARD_QUOTA_BLOCKED")[] | null;
    };
    AdminEmbeddingOutboxResumeView: {
      /** Format: int32 */
      resumedCount: number;
      statuses: string[];
      /** Format: uuid */
      projectId?: string;
    };
    /** @enum {string} */
    IntelligenceTemplateType: "PERSONA" | "PROJECT_RULE" | "PROJECT_SKILL";
    IntelligenceTemplateView: {
      /** Format: uuid */
      id: string;
      templateType: components["schemas"]["IntelligenceTemplateType"];
      name: string;
      description?: string | null;
      content: string;
      defaultEnforcementLevel?:
        | components["schemas"]["RuleEnforcementLevel"]
        | null;
      createdByUserId?: string | null;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    AdminTemplateCreateInput: {
      templateType: components["schemas"]["IntelligenceTemplateType"];
      name: string;
      description?: string | null;
      content: string;
      defaultEnforcementLevel?:
        | components["schemas"]["RuleEnforcementLevel"]
        | null;
    };
    AdminTemplatePatchInput: {
      name?: string;
      description?: string | null;
      content?: string;
      defaultEnforcementLevel?: components["schemas"]["RuleEnforcementLevel"];
    };
    /** @enum {string} */
    PromptTaskType:
      | "CHAT_MAIN"
      | "CHAT_SUB_BRANCH"
      | "MAIN_STAGE_CONDENSATION"
      | "CONVERSATION_CONDENSATION"
      | "SUB_BRANCH_CHERRY_PICK_CONDENSE"
      | "SUB_BRANCH_CONDENSE_ALL"
      | "CHAPTER_TOPIC_DETECTION"
      | "CHAPTER_SUMMARY_GENERATION";
    AdminPromptTemplateView: {
      /** Format: uuid */
      id: string;
      taskType: components["schemas"]["PromptTaskType"];
      version: number;
      name: string;
      templateBody: string;
      isActive: boolean;
      updatedByUserId?: string | null;
      /** Format: date-time */
      createdAt: string;
    };
    AdminPromptTemplateCreateInput: {
      taskType: components["schemas"]["PromptTaskType"];
      name: string;
      templateBody: string;
    };
    PrivacyAcknowledgementInput: {
      /** Format: uuid */
      credentialId: string;
      /** Format: int64 */
      credentialVersion: number;
      disclosureVersion: string;
      scope: components["schemas"]["DisclosureScope"];
    };
    PrivacyAcknowledgementView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      credentialId: string;
      /** Format: int64 */
      credentialVersion: number;
      disclosureVersion: string;
      scope: components["schemas"]["DisclosureScope"];
      effectiveTier: components["schemas"]["DeclaredTier"];
      googleCloudProjectRef?: string | null;
      /** Format: date-time */
      acknowledgedAt: string;
    };
    /** @enum {string} */
    RuleEnforcementLevel: "MANDATORY" | "OVERRIDABLE";
    ProjectRuleView: {
      /** Format: uuid */
      id: string;
      name: string;
      enforcementLevel: components["schemas"]["RuleEnforcementLevel"];
      content: string;
      /** Format: int32 */
      priority: number;
      isEnabled: boolean;
    };
    ProjectRuleCreateInput: {
      name: string;
      content: string;
      /** @default OVERRIDABLE */
      enforcementLevel: components["schemas"]["RuleEnforcementLevel"];
      /**
       * Format: int32
       * @default 100
       */
      priority: number;
      /** @default true */
      isEnabled: boolean;
    };
    ProjectRulePatchInput: {
      name?: string;
      content?: string;
      enforcementLevel?: components["schemas"]["RuleEnforcementLevel"];
      /** Format: int32 */
      priority?: number;
      isEnabled?: boolean;
    };
    ProjectSkillCreateInput: {
      name: string;
      description?: string | null;
      content: string;
      /**
       * Format: int32
       * @default 100
       */
      priority: number;
      /** @default true */
      isEnabled: boolean;
    };
    ProjectIntelligenceView: {
      projectIntelligenceEnabled: boolean;
      projectInformation: string | null;
      rules: components["schemas"]["ProjectRuleView"][];
      skills: components["schemas"]["SkillView"][];
    };
    ProjectIntelligenceUpdateInput: {
      projectIntelligenceEnabled?: boolean;
      projectInformation?: string | null;
    };
    ChapterOutlineItem: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      mainStageId: string;
      title: string;
      /** Format: int32 */
      displayOrder: number;
    };
    SubBranchOutlineItem: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      mainStageId: string;
      /** Format: uuid */
      anchorTurnId: string;
      title: string;
    };
    ConversationOutlineView: {
      /** Format: uuid */
      conversationId: string;
      stages: components["schemas"]["StageView"][];
      chapters: components["schemas"]["ChapterOutlineItem"][];
      subBranches: components["schemas"]["SubBranchOutlineItem"][];
    };
    ContextIndicatorView: {
      /** Format: uuid */
      projectId: string;
      conversationId: string | null;
      /** Format: uuid */
      mainStageId: string;
      subBranchId: string | null;
      personalIntelligenceEnabled: boolean;
      projectIntelligenceEnabled: boolean;
      /** Format: int32 */
      mandatoryRules: number;
      /** Format: int32 */
      overridableRules: number;
      /** Format: int32 */
      activeSkills: number;
      /** Format: int32 */
      activeWindowTurns: number;
      /** Format: int32 */
      historyTurnsCount: number;
      /** Format: int32 */
      estimatedInputTokens: number;
      /** Format: int32 */
      estimatedTokensBeforeTruncation: number;
      /** Format: int32 */
      softCapTokens: number;
      /** Format: double */
      safetyMultiplier: number;
      pruningApplied: boolean;
      historyTruncated: boolean;
      overBudget: boolean;
      rolloverSuggested: boolean;
      effectivePrivacyTier: components["schemas"]["PrivacyTier"];
      mixedTierWarning: boolean;
    };
    UsageQuotaView: {
      /** Format: int64 */
      maxMonthlyTokens: number | null;
      /** Format: int64 */
      quotaRemainingTokens: number | null;
    };
    ProjectUsageSummary: {
      /** Format: uuid */
      projectId: string | null;
      projectName: string;
      /** Format: int64 */
      inputTokens: number;
      /** Format: int64 */
      outputTokens: number;
      /** Format: int64 */
      totalTokens: number;
      /** Format: int64 */
      requests: number;
    };
    TaskTypeUsageSummary: {
      taskType: string;
      /** Format: int64 */
      inputTokens: number;
      /** Format: int64 */
      outputTokens: number;
      /** Format: int64 */
      totalTokens: number;
      /** Format: int64 */
      requests: number;
    };
    UsageRecordItemView: {
      /** Format: uuid */
      providerCallId: string;
      /** Format: uuid */
      correlationId: string;
      /** Format: uuid */
      projectId: string | null;
      taskType: string;
      model: string;
      ownerScope: string;
      credentialTier: string;
      executionStatus: string;
      usageStatus: string;
      /** Format: int64 */
      inputTokens: number;
      /** Format: int64 */
      outputTokens: number;
      /** Format: int64 */
      totalTokens: number;
      /** Format: int32 */
      estimatedInputTokens: number | null;
      /** Format: date-time */
      occurredAt: string;
      /** Format: date-time */
      completedAt: string | null;
    };
    UsageSummaryView: {
      periodYm: string;
      /** Format: int64 */
      totalInputTokens: number;
      /** Format: int64 */
      totalOutputTokens: number;
      /** Format: int64 */
      totalTokens: number;
      /** Format: int64 */
      totalRequests: number;
      quota: components["schemas"]["UsageQuotaView"];
      byProject: components["schemas"]["ProjectUsageSummary"][];
      byTaskType: components["schemas"]["TaskTypeUsageSummary"][];
      recentRecords: components["schemas"]["UsageRecordItemView"][];
    };
    /** @enum {string} */
    SotDecisionStatus: "ACTIVE" | "SUPERSEDED" | "REVOKED";
    /** @enum {string} */
    SotEvidenceKind: "KB_ITEM" | "MAIN_TURN" | "SUB_BRANCH_TURN";
    /** @enum {string} */
    SotEvidenceStatus: "AVAILABLE" | "UNAVAILABLE";
    SotDecisionEvidenceInput: {
      evidenceKind: components["schemas"]["SotEvidenceKind"];
      /** Format: uuid */
      evidenceSourceId: string;
      displayLabel?: string | null;
    };
    SotDecisionEvidenceView: {
      /** Format: uuid */
      id: string;
      evidenceKind: components["schemas"]["SotEvidenceKind"];
      /** Format: uuid */
      evidenceSourceId: string;
      displayLabel?: string | null;
      evidenceStatus: components["schemas"]["SotEvidenceStatus"];
      /** Format: uuid */
      tombstoneId?: string | null;
      /** Format: date-time */
      createdAt: string;
    };
    SotDecisionCreateInput: {
      userConfirmed: boolean;
      title: string;
      scopeDescription: string;
      decisionContent: string;
      rationale: string;
      evidences: components["schemas"]["SotDecisionEvidenceInput"][];
    };
    SotDecisionView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId: string;
      title: string;
      scopeDescription: string;
      decisionContent: string;
      rationale?: string | null;
      status: components["schemas"]["SotDecisionStatus"];
      /** Format: uuid */
      supersedesDecisionId?: string | null;
      /** Format: uuid */
      confirmedByUserId: string;
      /** Format: date-time */
      confirmedAt: string;
      /** Format: int64 */
      sourceRevision: number;
      evidenceStatus: components["schemas"]["SotEvidenceStatus"];
      evidences: components["schemas"]["SotDecisionEvidenceView"][];
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    SotDecisionListView: {
      items: components["schemas"]["SotDecisionView"][];
    };
    /** @enum {string} */
    KnowledgeItemType:
      | "MAIN_TURN"
      | "SUB_BRANCH_SELECTION"
      | "CONDENSED_CONTEXT_NOTE"
      | "PROMOTED_QUOTE";
    /** @enum {string} */
    KnowledgeSourceLinkStatus: "AVAILABLE" | "UNAVAILABLE";
    /** @enum {string} */
    KnowledgeEmbeddingStatus:
      | "NOT_INDEXED"
      | "PENDING"
      | "IN_PROGRESS"
      | "INDEXED"
      | "PARTIAL"
      | "CONFIGURATION_BLOCKED"
      | "HARD_QUOTA_BLOCKED"
      | "FAILED";
    KnowledgeEmbeddingSummaryView: {
      embeddingStatus: components["schemas"]["KnowledgeEmbeddingStatus"];
      /** Format: int32 */
      totalChunks: number;
      /** Format: int32 */
      embeddedChunks: number;
      /** Format: int32 */
      pendingChunks: number;
      /** Format: int32 */
      failedOrBlockedChunks: number;
      lastErrorCode?: string | null;
    };
    KnowledgeItemView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId: string;
      itemType: components["schemas"]["KnowledgeItemType"];
      /** Format: uuid */
      sourceConversationId?: string | null;
      /** Format: uuid */
      sourceStageId?: string | null;
      /** Format: uuid */
      sourceTurnId?: string | null;
      /** Format: uuid */
      sourceBranchId?: string | null;
      /** Format: uuid */
      promotedFromQuoteRefId?: string | null;
      /** Format: uuid */
      sourceTombstoneId?: string | null;
      sourceTombstoneLabel?: string | null;
      sourceLinkStatus: components["schemas"]["KnowledgeSourceLinkStatus"];
      /** Format: int64 */
      sourceRevision: number;
      title?: string | null;
      content: string;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    KnowledgeItemDetailView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId: string;
      itemType: components["schemas"]["KnowledgeItemType"];
      /** Format: uuid */
      sourceConversationId?: string | null;
      /** Format: uuid */
      sourceStageId?: string | null;
      /** Format: uuid */
      sourceTurnId?: string | null;
      /** Format: uuid */
      sourceBranchId?: string | null;
      /** Format: uuid */
      promotedFromQuoteRefId?: string | null;
      /** Format: uuid */
      sourceTombstoneId?: string | null;
      sourceTombstoneLabel?: string | null;
      sourceLinkStatus: components["schemas"]["KnowledgeSourceLinkStatus"];
      /** Format: int64 */
      sourceRevision: number;
      title?: string | null;
      content: string;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
      embeddingSummary: components["schemas"]["KnowledgeEmbeddingSummaryView"];
    };
    KnowledgeItemListView: {
      items: components["schemas"]["KnowledgeItemView"][];
    };
    PromoteQuoteInput: {
      userConfirmed: boolean;
      title?: string | null;
    };
    /** @enum {string} */
    ContextBoxTargetKind: "MAIN_STAGE" | "CHAPTER" | "TURN" | "SUB_BRANCH";
    ContextBoxItemView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      projectId: string;
      /** Format: uuid */
      conversationId?: string | null;
      targetKind: components["schemas"]["ContextBoxTargetKind"];
      /** Format: uuid */
      targetId: string;
      summarySnippet?: string | null;
      linkStatus: components["schemas"]["KnowledgeSourceLinkStatus"];
      /** Format: uuid */
      tombstoneId?: string | null;
      tombstoneLabel?: string | null;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    ContextBoxListView: {
      items: components["schemas"]["ContextBoxItemView"][];
    };
    /** @enum {string} */
    ProjectSearchType: "TURN" | "KB_ITEM" | "SOT_RECORD" | "CHAPTER";
    ProjectSearchHitView: {
      type: components["schemas"]["ProjectSearchType"];
      sourceKind?: components["schemas"]["QuoteSourceKind"] | null;
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      conversationId?: string | null;
      /** Format: uuid */
      mainStageId?: string | null;
      /** Format: uuid */
      subBranchId?: string | null;
      title?: string | null;
      snippet: string;
      sourceRevision: string;
      /** Format: date-time */
      updatedAt: string;
    };
    ProjectSearchView: {
      query: string;
      items: components["schemas"]["ProjectSearchHitView"][];
    };
    MainReferenceChapterCandidateView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      mainStageId: string;
      title: string;
      /** Format: int32 */
      displayOrder: number;
      /** Format: int64 */
      startSequenceNo?: number | null;
      /** Format: int64 */
      endSequenceNo?: number | null;
      sourceRevision: string;
    };
    MainReferenceTurnCandidateView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      mainStageId: string;
      /** Format: uuid */
      chapterId?: string | null;
      /** Format: int64 */
      sequenceNo: number;
      sourceRevision: string;
      previewSnippet: string;
      /** Format: date-time */
      createdAt: string;
    };
    MainReferenceStageCandidateView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      parentStageId?: string | null;
      /** Format: int32 */
      stageOrder: number;
      title: string;
      /** @enum {string} */
      status: "ACTIVE" | "LOCKED_READONLY";
      chapters: components["schemas"]["MainReferenceChapterCandidateView"][];
      turns: components["schemas"]["MainReferenceTurnCandidateView"][];
    };
    MainReferenceCandidatesView: {
      /** Format: uuid */
      projectId: string;
      /** Format: uuid */
      conversationId: string;
      stages: components["schemas"]["MainReferenceStageCandidateView"][];
    };
    DualPaneSourceView: {
      sourceKind: components["schemas"]["QuoteSourceKind"];
      /** Format: uuid */
      sourceId: string;
      /** Format: uuid */
      projectId: string;
      /** Format: uuid */
      conversationId?: string | null;
      /** Format: uuid */
      mainStageId?: string | null;
      /** Format: uuid */
      subBranchId?: string | null;
      /** Format: uuid */
      chapterId?: string | null;
      title?: string | null;
      content: string;
      sourceRevision: string;
      /** @enum {string} */
      availabilityStatus: "AVAILABLE";
      recordStatus?: string | null;
      sourceLinkStatus: components["schemas"]["KnowledgeSourceLinkStatus"];
      /** Format: date-time */
      updatedAt: string;
    };
    StageCreateInput: {
      title?: string;
    };
    SubBranchCreateInput: {
      /** Format: uuid */
      anchorTurnId: string;
      title: string;
    };
    SubBranchView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      mainStageId: string;
      /** Format: uuid */
      anchorTurnId: string;
      title: string;
      status: components["schemas"]["ConversationStatus"];
      /** Format: date-time */
      createdAt: string;
    };
    BranchTurnPage: {
      anchor: components["schemas"]["Turn"];
      items: components["schemas"]["Turn"][];
      /** Format: int64 */
      nextAfterSequence: number;
      hasMore: boolean;
    };
    RetroactivePreviewInput: {
      /** Format: uuid */
      anchorTurnId: string;
      title: string;
      turnIds: string[];
    };
    RetroactiveSelection: {
      /** Format: uuid */
      anchorTurnId: string;
      title: string;
      turnIds: string[];
      fingerprint: string;
    };
    TurnSelectionInput: {
      turnIds: string[];
    };
    SelectionResult: {
      id?: string | null;
      knowledgeItemIds: string[];
    };
    CondenseInput:
      | {
          /** @enum {string} */
          mode: "ALL";
        }
      | {
          /** @enum {string} */
          mode: "CHERRY_PICK";
          turnIds: string[];
        };
    CondenseConfirmInput: {
      content?: string;
    };
    KnowledgeItemResult: {
      /** Format: uuid */
      knowledgeItemId: string;
    };
    WorkspaceJobAccepted: {
      /** Format: uuid */
      jobId: string;
    };
    ChapterCreateInput: {
      title: string;
      /** Format: int64 */
      startSequenceNo: number;
      /** Format: int64 */
      endSequenceNo: number;
    };
    ChapterEditInput: {
      title?: string;
      /** Format: int64 */
      startSequenceNo?: number;
      /** Format: int64 */
      endSequenceNo?: number;
      /** Format: int64 */
      splitAtSequenceNo?: number;
      splitTitle?: string;
      /** Format: uuid */
      mergeWithChapterId?: string;
      /** Format: int64 */
      expectedRevision?: number;
    };
    ChapterView: {
      /** Format: uuid */
      id: string;
      /** Format: uuid */
      mainStageId: string;
      title: string;
      /** Format: int64 */
      displayOrder: number;
      startSequenceNo: number | null;
      endSequenceNo: number | null;
      /** Format: int64 */
      sourceRevision: number;
    };
    ChapterSummaryApproval: {
      text?: string;
    };
    ChapterSummaryView: {
      /** Format: uuid */
      summaryId: string;
      /** @enum {string} */
      approvalStatus: "USER_APPROVED" | "USER_EDITED";
      text: string;
    };
    WorkspaceJobView: {
      /** Format: uuid */
      jobId: string;
      /** @enum {string} */
      status:
        | "PENDING"
        | "PROCESSING"
        | "REVIEW_REQUIRED"
        | "COMPLETED"
        | "FAILED"
        | "CANCELLED";
      /** @enum {string} */
      taskType:
        | "SUB_BRANCH_CHERRY_PICK_CONDENSE"
        | "SUB_BRANCH_CONDENSE_ALL"
        | "CHAPTER_TOPIC_DETECTION"
        | "CHAPTER_SUMMARY_GENERATION";
      turnIds: string[];
      draft?: string | null;
      suggestions?: components["schemas"]["ChapterCreateInput"][] | null;
      summaryId?: string | null;
      knowledgeItemId?: string | null;
      errorCode?: string | null;
    };
    /** @enum {string} */
    ExportScope:
      | "PROJECT_ARCHIVE"
      | "CONVERSATION"
      | "PERSONAL_INTELLIGENCE"
      | "PROJECT_CONFIGURATION";
    /** @enum {string} */
    ExportFormat: "MARKDOWN" | "JSON";
    /** @enum {string} */
    ExportStatus:
      | "PENDING"
      | "PROCESSING"
      | "COMPLETED"
      | "FAILED"
      | "EXPIRED"
      | "PURGED";
    /** @description projectId is required for every scope except PERSONAL_INTELLIGENCE. conversationId is required only for CONVERSATION. Other combinations are rejected. */
    ExportCreateInput: {
      exportScope: components["schemas"]["ExportScope"];
      exportFormat: components["schemas"]["ExportFormat"];
      /** Format: uuid */
      projectId?: string | null;
      /** Format: uuid */
      conversationId?: string | null;
    };
    ExportJobView: {
      /** Format: uuid */
      id: string;
      exportScope: components["schemas"]["ExportScope"];
      exportFormat: components["schemas"]["ExportFormat"];
      status: components["schemas"]["ExportStatus"];
      /** Format: uuid */
      projectId: string | null;
      /** Format: uuid */
      conversationId: string | null;
      fileName: string;
      /** Format: int64 */
      fileSizeBytes: number | null;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      completedAt: string | null;
      /** Format: date-time */
      expiresAt: string | null;
    };
    /** @enum {string} */
    LoginMethod: "PASSWORD" | "GOOGLE";
    AdminUserView: {
      /** Format: uuid */
      id: string;
      email: string;
      displayName: string;
      loginMethods: components["schemas"]["LoginMethod"][];
      role: components["schemas"]["UserRole"];
      status: components["schemas"]["UserStatus"];
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
    };
    AdminUsersPage: {
      items: components["schemas"]["AdminUserView"][];
      /** Format: int32 */
      page: number;
      /** Format: int32 */
      size: number;
      /** Format: int64 */
      totalElements: number;
      /** Format: int32 */
      totalPages: number;
      hasNext: boolean;
    };
    AdminUserPatchInput: {
      role?: components["schemas"]["UserRole"];
      status?: components["schemas"]["UserStatus"];
    };
    /** @enum {string} */
    DeletionTargetType: "MAIN_STAGE" | "CONVERSATION" | "PROJECT";
    /** @enum {string} */
    DeletionSessionStatus:
      | "PREPARING"
      | "READY_FOR_CONFIRM"
      | "EXECUTING"
      | "COMPLETED"
      | "ABORTED"
      | "CANCELLED";
    /** @enum {string} */
    DeletionStageStatus:
      | "PENDING"
      | "PROCESSING"
      | "REVIEW_REQUIRED"
      | "SAVED"
      | "FAILED"
      | "SKIPPED";
    ProjectDeletionPreviewResponse: {
      /** Format: uuid */
      projectId: string;
      projectName: string;
      /** Format: int64 */
      conversationCount: number;
      /** Format: int64 */
      mainStageCount: number;
      /** Format: int64 */
      subBranchCount: number;
      /** Format: int64 */
      turnCount: number;
      /** Format: int64 */
      activeKnowledgeItemCount: number;
      /** Format: int64 */
      sotDecisionCount: number;
      /** Format: int64 */
      exportJobCount: number;
    };
    ProjectDeletionRequest: {
      confirmProjectName: string;
    };
    DeletionAcceptedResponse: {
      /** Format: uuid */
      deletionSessionId: string;
      /** Format: uuid */
      jobId: string;
      /** Format: uuid */
      projectId: string;
      status: string;
    };
    DeletionDraftUnit: {
      title: string;
      content: string;
    };
    DeletionStageItemResponse: {
      /** Format: uuid */
      stageId: string;
      stageTitle: string;
      /** Format: int32 */
      stageOrder: number;
      stageStatus: components["schemas"]["DeletionStageStatus"];
      /** Format: uuid */
      condensationJobId: string | null;
      errorCode: string | null;
      skipWarningAcknowledged: boolean;
      draftUnits: components["schemas"]["DeletionDraftUnit"][];
      savedKnowledgeItemIds: string[];
    };
    DeletionSessionResponse: {
      /** Format: uuid */
      sessionId: string;
      /** Format: uuid */
      projectId: string;
      targetType: components["schemas"]["DeletionTargetType"];
      /** Format: uuid */
      targetId: string;
      status: components["schemas"]["DeletionSessionStatus"];
      canExecute: boolean;
      /** Format: date-time */
      createdAt: string;
      /** Format: date-time */
      updatedAt: string;
      /** Format: date-time */
      finishedAt: string | null;
      stages: components["schemas"]["DeletionStageItemResponse"][];
    };
    DeletionKnowledgeUnitInput: {
      title: string;
      content: string;
    };
    ConfirmDeletionKnowledgeRequest: {
      items: components["schemas"]["DeletionKnowledgeUnitInput"][];
    };
    DeletionSkipRequest: {
      skipWarningAcknowledged: boolean;
    };
  };
  responses: {
    /** @description Normalized workspace error */
    WorkspaceError: {
      headers: {
        [name: string]: unknown;
      };
      content: {
        "application/json": components["schemas"]["ErrorEnvelope"];
      };
    };
  };
  parameters: {
    projectId: string;
    conversationId: string;
    stageId: string;
    branchId: string;
    turnId: string;
    jobId: string;
    chapterId: string;
    summaryId: string;
    idempotencyKey: string;
  };
  requestBodies: never;
  headers: never;
  pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
  createChatRequest: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": string;
      };
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ChatInput"];
      };
    };
    responses: {
      /** @description Committed acceptance or idempotent replay */
      202: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ChatAccepted"];
        };
      };
      /** @description Normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      410: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  readChatEvents: {
    parameters: {
      query?: {
        cursor?: string;
      };
      header?: {
        "Last-Event-ID"?: string;
      };
      path: {
        requestId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Read committed backlog then live events; header cursor wins; GET never dispatches provider work */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "text/event-stream": string;
        };
      };
      /** @description Normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      410: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getChatRequestStatus: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        requestId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Current committed request status */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["RequestStatus"];
        };
      };
      /** @description Normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      410: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  cancelChatRequest: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        requestId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Idempotent application cancellation or existing terminal status */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["CancelResult"];
        };
      };
      /** @description Normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      410: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Normalized API error */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getUsageSummary: {
    parameters: {
      query?: {
        periodYm?: string;
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Usage summary for requested UTC YYYY-MM period */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["UsageSummaryView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getCurrentProfile: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["UserProfile"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchCurrentProfile: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProfilePatch"];
      };
    };
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["UserProfile"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getPersonalIntelligence: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["PersonalIntelligenceView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  updatePersonalIntelligence: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["PersonalIntelligenceUpdateInput"];
      };
    };
    responses: {
      /** @description Updated personal intelligence settings and skill list */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["PersonalIntelligenceView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createPersonalSkill: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["SkillCreateInput"];
      };
    };
    responses: {
      /** @description Workspace response */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SkillView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deletePersonalSkill: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        skillId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description No content */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchPersonalSkill: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        skillId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["SkillPatchInput"];
      };
    };
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SkillView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getUserCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Safe user credential status (never returns raw API key) */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["UserCredentialStatusView"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  upsertUserCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["CredentialUpsertInput"];
      };
    };
    responses: {
      /** @description Credential verified, envelope-encrypted, and saved */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["UserCredentialStatusView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteUserCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Credential removed or already absent */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  verifyUserCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["CredentialVerifyInput"];
      };
    };
    responses: {
      /** @description Credential verification result */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["CredentialVerifyView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  acknowledgePrivacyDisclosure: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["PrivacyAcknowledgementInput"];
      };
    };
    responses: {
      /** @description Existing acknowledgement returned idempotently */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["PrivacyAcknowledgementView"];
        };
      };
      /** @description New privacy disclosure acknowledgement recorded */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["PrivacyAcknowledgementView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listProjects: {
    parameters: {
      query?: {
        page?: number;
        size?: number;
        status?: components["schemas"]["ProjectWritableStatus"];
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectsPage"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createProject: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectCreateInput"];
      };
    };
    responses: {
      /** @description Workspace response */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getProject: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteProject: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectDeletionRequest"];
      };
    };
    responses: {
      /** @description Project deletion accepted and cleanup job queued */
      202: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionAcceptedResponse"];
        };
      };
      400: components["responses"]["WorkspaceError"];
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  patchProject: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectPatchInput"];
      };
    };
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getProjectDeletionPreview: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Preview of resources affected by project deletion */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectDeletionPreviewResponse"];
        };
      };
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  startMainStageDeletionSession: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Main stage deletion session created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
      422: components["responses"]["WorkspaceError"];
    };
  };
  startConversationDeletionSession: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Conversation deletion session created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
      422: components["responses"]["WorkspaceError"];
    };
  };
  getDeletionSession: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        sessionId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deletion session status and stage drafts */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  retryDeletionStageCondensation: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        sessionId: string;
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Stage condensation re-queued */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
      422: components["responses"]["WorkspaceError"];
      503: components["responses"]["WorkspaceError"];
    };
  };
  confirmDeletionStageKnowledge: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        sessionId: string;
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ConfirmDeletionKnowledgeRequest"];
      };
    };
    responses: {
      /** @description Condensed knowledge saved and stage marked SAVED */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      400: components["responses"]["WorkspaceError"];
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  skipDeletionStage: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        sessionId: string;
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["DeletionSkipRequest"];
      };
    };
    responses: {
      /** @description Stage marked SKIPPED with user acknowledgement */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      400: components["responses"]["WorkspaceError"];
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  cancelDeletionSession: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        sessionId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deletion session cancelled and scope statuses restored */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  executeDeletionSession: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        sessionId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deletion executed atomically with soft-deleted source KB and tombstones */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DeletionSessionResponse"];
        };
      };
      400: components["responses"]["WorkspaceError"];
      401: components["responses"]["WorkspaceError"];
      403: components["responses"]["WorkspaceError"];
      404: components["responses"]["WorkspaceError"];
      409: components["responses"]["WorkspaceError"];
    };
  };
  getProjectIntelligence: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Project intelligence toggle, background text, rules, and skills */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectIntelligenceView"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  updateProjectIntelligence: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectIntelligenceUpdateInput"];
      };
    };
    responses: {
      /** @description Updated project intelligence configuration */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectIntelligenceView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createProjectRule: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectRuleCreateInput"];
      };
    };
    responses: {
      /** @description Created project rule */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectRuleView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteProjectRule: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        ruleId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deleted project rule */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchProjectRule: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        ruleId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectRulePatchInput"];
      };
    };
    responses: {
      /** @description Updated project rule */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectRuleView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createProjectSkill: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ProjectSkillCreateInput"];
      };
    };
    responses: {
      /** @description Created project skill */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SkillView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteProjectSkill: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        skillId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deleted project skill */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchProjectSkill: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        skillId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["SkillPatchInput"];
      };
    };
    responses: {
      /** @description Updated project skill */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SkillView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listConversations: {
    parameters: {
      query?: {
        page?: number;
        size?: number;
        status?: components["schemas"]["ProjectWritableStatus"];
      };
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ConversationsPage"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createConversation: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["TitleCreateInput"];
      };
    };
    responses: {
      /** @description Workspace response */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ConversationView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchConversation: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        conversationId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ConversationPatchInput"];
      };
    };
    responses: {
      /** @description Workspace response */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ConversationView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      429: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getConversationOutline: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        conversationId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Main Stages in stage order, with their chapters and anchored sub-branches */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ConversationOutlineView"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listMainStageTurns: {
    parameters: {
      query?: {
        afterSequence?: number;
        beforeSequence?: number;
        limit?: number;
      };
      header?: never;
      path: {
        projectId: string;
        stageId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Paginated committed Main-route turns ordered by sequenceNo ascending */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["Turns"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getStageContextIndicator: {
    parameters: {
      query?: {
        subBranchId?: string;
      };
      header?: never;
      path: {
        projectId: string;
        stageId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Real-time compiled context indicator metrics for the stage or sub-branch */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ContextIndicatorView"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getConversationStageContextIndicator: {
    parameters: {
      query?: {
        subBranchId?: string;
      };
      header?: never;
      path: {
        projectId: string;
        convId: string;
        stageId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Real-time compiled context indicator metrics scoped by conversation, stage, and optional sub-branch */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ContextIndicatorView"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listSotDecisions: {
    parameters: {
      query?: {
        includeHistorical?: boolean;
      };
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Source of Truth decisions */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SotDecisionListView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createSotDecision: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": string;
      };
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["SotDecisionCreateInput"];
      };
    };
    responses: {
      /** @description Created Source of Truth decision or idempotent replay */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SotDecisionView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  supersedeSotDecision: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": string;
      };
      path: {
        projectId: string;
        decisionId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["SotDecisionCreateInput"];
      };
    };
    responses: {
      /** @description Newly created ACTIVE Source of Truth decision or idempotent replay */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SotDecisionView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      422: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  revokeSotDecision: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": string;
      };
      path: {
        projectId: string;
        decisionId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Revoked Source of Truth decision or idempotent replay */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SotDecisionView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listKnowledgeItems: {
    parameters: {
      query?: {
        itemType?: components["schemas"]["KnowledgeItemType"];
        query?: string;
      };
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Active knowledge items in project */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["KnowledgeItemListView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getKnowledgeItem: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        itemId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Knowledge item details */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["KnowledgeItemDetailView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteKnowledgeItem: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        itemId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Knowledge item soft-deleted */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  promoteQuote: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": string;
      };
      path: {
        projectId: string;
        quoteRefId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["PromoteQuoteInput"];
      };
    };
    responses: {
      /** @description Promoted knowledge item or idempotent replay */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["KnowledgeItemDetailView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listContextBoxItems: {
    parameters: {
      query?: {
        conversationId?: string;
      };
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Context Box navigation items */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ContextBoxListView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  searchProjectWorkspace: {
    parameters: {
      query: {
        q: string;
        types?: components["schemas"]["ProjectSearchType"][];
        limit?: number;
      };
      header?: never;
      path: {
        projectId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Matching active workspace hits */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ProjectSearchView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listMainReferenceCandidates: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        convId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Main reference candidates in conversation */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["MainReferenceCandidatesView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getDualPaneSource: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: string;
        sourceKind: components["schemas"]["QuoteSourceKind"];
        sourceId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Verbatim Dual-Pane source content */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["DualPaneSourceView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Source deleted (410 SOURCE_DELETED with minimal tombstone metadata) */
      410: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listConversationStageTurns: {
    parameters: {
      query?: {
        afterSequence?: number;
        beforeSequence?: number;
        limit?: number;
      };
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["Turns"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  rolloverStage: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody?: {
      content: {
        "application/json": components["schemas"]["StageCreateInput"];
      };
    };
    responses: {
      /** @description Created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["StageView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  macroForkStage: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody?: {
      content: {
        "application/json": components["schemas"]["StageCreateInput"];
      };
    };
    responses: {
      /** @description Created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["StageView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  createSubBranch: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["SubBranchCreateInput"];
      };
    };
    responses: {
      /** @description Created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SubBranchView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  deleteSubBranch: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deleted */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  updateSubBranch: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ConversationPatchInput"];
      };
    };
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SubBranchView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  listSubBranchTurns: {
    parameters: {
      query?: {
        afterSequence?: number;
        limit?: number;
      };
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["BranchTurnPage"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  deleteBranchTurn: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
        turnId: components["parameters"]["turnId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Deleted */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  previewRetroactiveBranch: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["RetroactivePreviewInput"];
      };
    };
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["RetroactiveSelection"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  applyRetroactiveBranch: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["RetroactiveSelection"];
      };
    };
    responses: {
      /** @description Created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SubBranchView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  mergeBranchSelection: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["TurnSelectionInput"];
      };
    };
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["SelectionResult"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  condenseBranch: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["CondenseInput"];
      };
    };
    responses: {
      /** @description Accepted */
      202: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["WorkspaceJobAccepted"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  getCondenseDraft: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
        jobId: components["parameters"]["jobId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["WorkspaceJobView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  confirmCondenseDraft: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        branchId: components["parameters"]["branchId"];
        jobId: components["parameters"]["jobId"];
      };
      cookie?: never;
    };
    requestBody?: {
      content: {
        "application/json": components["schemas"]["CondenseConfirmInput"];
      };
    };
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["KnowledgeItemResult"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  readWorkspaceJob: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        jobId: components["parameters"]["jobId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["WorkspaceJobView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  createChapter: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ChapterCreateInput"];
      };
    };
    responses: {
      /** @description Created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ChapterView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  editChapter: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
        chapterId: components["parameters"]["chapterId"];
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ChapterEditInput"];
      };
    };
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ChapterView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  detectChapterTopics: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Accepted */
      202: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["WorkspaceJobAccepted"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  generateChapterSummary: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": components["parameters"]["idempotencyKey"];
      };
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
        chapterId: components["parameters"]["chapterId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Accepted */
      202: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["WorkspaceJobAccepted"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  approveChapterSummary: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        projectId: components["parameters"]["projectId"];
        conversationId: components["parameters"]["conversationId"];
        stageId: components["parameters"]["stageId"];
        chapterId: components["parameters"]["chapterId"];
        summaryId: components["parameters"]["summaryId"];
      };
      cookie?: never;
    };
    requestBody?: {
      content: {
        "application/json": components["schemas"]["ChapterSummaryApproval"];
      };
    };
    responses: {
      /** @description OK */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ChapterSummaryView"];
        };
      };
      default: components["responses"]["WorkspaceError"];
    };
  };
  createExport: {
    parameters: {
      query?: never;
      header: {
        "Idempotency-Key": string;
      };
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["ExportCreateInput"];
      };
    };
    responses: {
      /** @description Export job or idempotent replay */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ExportJobView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getExport: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        exportId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Export job */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ExportJobView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  downloadExport: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        exportId: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Export file; the media type follows exportFormat */
      200: {
        headers: {
          /** @description attachment with the file name */
          "Content-Disposition"?: string;
          [name: string]: unknown;
        };
        content: {
          "text/markdown": string;
          "application/json": {
            [key: string]: unknown;
          };
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      409: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description The exported conversation was deleted (SOURCE_DELETED) */
      410: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listAdminUsers: {
    parameters: {
      query?: {
        page?: number;
        size?: number;
        email?: string;
        role?: components["schemas"]["UserRole"];
        status?: components["schemas"]["UserStatus"];
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Paged admin user accounts */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminUsersPage"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchAdminUser: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        userId: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminUserPatchInput"];
      };
    };
    responses: {
      /** @description Updated user account */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminUserView"];
        };
      };
      /** @description Safe normalized API error */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Safe normalized API error */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getAdminPlatformCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Platform credential metadata, or an empty object when not configured */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPlatformCredentialView"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  upsertAdminPlatformCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminPlatformCredentialUpsertInput"];
      };
    };
    responses: {
      /** @description Platform credential configured */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPlatformCredentialView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description PLATFORM_CREDENTIAL_UNAVAILABLE or PROVIDER_UNAVAILABLE */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteAdminPlatformCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Platform credential removed or absent */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  verifyAdminPlatformCredential: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminPlatformCredentialVerifyInput"];
      };
    };
    responses: {
      /** @description Verification result */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["CredentialVerifyView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description PROVIDER_UNAVAILABLE */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getAdminTaskModels: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Task model registry */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminTaskModelView"][];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  updateAdminTaskModel: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        taskType:
          | "CHAT_MAIN"
          | "CHAT_SUB_BRANCH"
          | "MAIN_STAGE_CONDENSATION"
          | "CONVERSATION_CONDENSATION"
          | "SUB_BRANCH_CHERRY_PICK_CONDENSE"
          | "SUB_BRANCH_CONDENSE_ALL"
          | "CHAPTER_TOPIC_DETECTION"
          | "CHAPTER_SUMMARY_GENERATION"
          | "KB_CHUNK_EMBEDDING"
          | "QUERY_EMBEDDING";
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminTaskModelUpdateInput"];
      };
    };
    responses: {
      /** @description Task model configuration updated */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminTaskModelView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description Task type not found */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  rotateAdminCredentialKek: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description KEK rotation job queued or already active */
      202: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["KekRotationJobView"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description PROVIDER_UNAVAILABLE */
      503: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getAdminCredentialKekRotationJob: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        jobId: components["parameters"]["jobId"];
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description KEK rotation job status */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["KekRotationJobView"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getAdminPlatformSettings: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Platform settings */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPlatformSettingView"][];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  updateAdminPlatformSetting: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        key:
          | "max_input_tokens_soft_cap"
          | "explicit_ref_cap_ratio"
          | "embedding_worker_tpm_limit";
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminPlatformSettingUpdateInput"];
      };
    };
    responses: {
      /** @description Platform setting updated */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPlatformSettingView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listAdminQuotaLimits: {
    parameters: {
      query?: {
        scopeType?: components["schemas"]["QuotaScopeType"];
        scopeId?: string;
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Configured quota limits */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminQuotaLimitView"][];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  upsertAdminQuotaLimit: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminQuotaLimitUpsertInput"];
      };
    };
    responses: {
      /** @description Quota limit saved */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminQuotaLimitView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteAdminQuotaLimit: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        id: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Quota limit deleted */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listAdminAiJobs: {
    parameters: {
      query?: {
        page?: number;
        size?: number;
        status?: string;
        jobType?: string;
        projectId?: string;
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description AI jobs page */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminAiJobsPage"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listAdminEmbeddingOutbox: {
    parameters: {
      query?: {
        page?: number;
        size?: number;
        status?: string;
        projectId?: string;
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Embedding outbox page */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminEmbeddingOutboxPage"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  resumeAdminEmbeddingOutbox: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: {
      content: {
        "application/json": components["schemas"]["AdminEmbeddingOutboxResumeInput"];
      };
    };
    responses: {
      /** @description Blocked embedding outbox rows resumed */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminEmbeddingOutboxResumeView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listTemplates: {
    parameters: {
      query?: {
        templateType?: components["schemas"]["IntelligenceTemplateType"];
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Intelligence templates list */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["IntelligenceTemplateView"][];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listAdminTemplates: {
    parameters: {
      query?: {
        templateType?: components["schemas"]["IntelligenceTemplateType"];
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Intelligence templates list */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["IntelligenceTemplateView"][];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createAdminTemplate: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminTemplateCreateInput"];
      };
    };
    responses: {
      /** @description Intelligence template created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["IntelligenceTemplateView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  getAdminTemplate: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        id: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Intelligence template detail */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["IntelligenceTemplateView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  deleteAdminTemplate: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        id: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Intelligence template deleted */
      204: {
        headers: {
          [name: string]: unknown;
        };
        content?: never;
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  patchAdminTemplate: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        id: string;
      };
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminTemplatePatchInput"];
      };
    };
    responses: {
      /** @description Intelligence template updated */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["IntelligenceTemplateView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  listAdminPromptTemplates: {
    parameters: {
      query?: {
        taskType?: components["schemas"]["PromptTaskType"];
      };
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Prompt templates list */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPromptTemplateView"][];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  createAdminPromptTemplate: {
    parameters: {
      query?: never;
      header?: never;
      path?: never;
      cookie?: never;
    };
    requestBody: {
      content: {
        "application/json": components["schemas"]["AdminPromptTemplateCreateInput"];
      };
    };
    responses: {
      /** @description Prompt template version created */
      201: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPromptTemplateView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
  activateAdminPromptTemplate: {
    parameters: {
      query?: never;
      header?: never;
      path: {
        id: string;
      };
      cookie?: never;
    };
    requestBody?: never;
    responses: {
      /** @description Prompt template version activated */
      200: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["AdminPromptTemplateView"];
        };
      };
      /** @description VALIDATION_ERROR */
      400: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description UNAUTHENTICATED */
      401: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description FORBIDDEN */
      403: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
      /** @description RESOURCE_NOT_FOUND */
      404: {
        headers: {
          [name: string]: unknown;
        };
        content: {
          "application/json": components["schemas"]["ErrorEnvelope"];
        };
      };
    };
  };
}
