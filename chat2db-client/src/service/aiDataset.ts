import createRequest from './base';

// 数据集接口类型定义
export interface IAiDataset {
  id?: number;
  name: string;
  description?: string;
  dataSourceId: number;
  dataSourceName?: string;
  databaseName?: string;
  schemaName?: string;
  userId?: number;
  tableNames?: string[];
  tableCount?: number;
  gmtCreate?: string;
  gmtModified?: string;
}

// 创建数据集请求
export interface ICreateAiDatasetRequest {
  name: string;
  description?: string;
  dataSourceId: number;
  databaseName?: string;
  schemaName?: string;
  tableNames?: string[];
}

// 更新数据集请求
export interface IUpdateAiDatasetRequest {
  id: number;
  name: string;
  description?: string;
  tableNames?: string[];
}

// 查询数据集请求
export interface IQueryAiDatasetRequest {
  name?: string;
  dataSourceId?: number;
  databaseName?: string;
  schemaName?: string;
  pageNo?: number;
  pageSize?: number;
}

// 分页结果
export interface IPageResult<T> {
  data: T[];
  total: number;
  pageNo: number;
  pageSize: number;
}

// API方法定义
const createAiDataset = createRequest<ICreateAiDatasetRequest, number>('/api/ai/dataset/create', {
  method: 'post',
});

const updateAiDataset = createRequest<IUpdateAiDatasetRequest, void>('/api/ai/dataset/update', {
  method: 'post',
});

const deleteAiDataset = createRequest<{ id: number }, void>('/api/ai/dataset/:id', {
  method: 'delete',
});

const getAiDataset = createRequest<{ id: number }, IAiDataset>('/api/ai/dataset/:id', {
  method: 'get',
});

const queryAiDatasetPage = createRequest<IQueryAiDatasetRequest, IPageResult<IAiDataset>>('/api/ai/dataset/page', {
  method: 'post',
});

const queryAiDatasetList = createRequest<IQueryAiDatasetRequest, IAiDataset[]>('/api/ai/dataset/list', {
  method: 'post',
});

const getDatasetTables = createRequest<{ datasetId: number }, string[]>('/api/ai/dataset/:datasetId/tables', {
  method: 'get',
});

export default {
  createAiDataset,
  updateAiDataset,
  deleteAiDataset,
  getAiDataset,
  queryAiDatasetPage,
  queryAiDatasetList,
  getDatasetTables,
};
