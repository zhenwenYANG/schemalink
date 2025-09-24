import React, { memo, useEffect, useMemo, useState, createContext, useContext } from 'react';
import styles from './index.less';
import classnames from 'classnames';
import Iconfont from '@/components/Iconfont';
import { Tooltip, Dropdown, message, Modal, Form, Input, Select } from 'antd';
import StarIcon from '@/assets/img/star.svg';
import { ITreeNode } from '@/typings';
import { TreeNodeType, databaseMap } from '@/constants';
import { treeConfig, switchIcon, ITreeConfigItem } from './treeConfig';
import { useCommonStore } from '@/store/common';
import { setCurrentWorkspaceGlobalExtend } from '@/pages/main/workspace/store/common';
import LoadingGracile from '@/components/Loading/LoadingGracile';
import { setFocusId, setFocusTreeNode, useTreeStore, clearTreeStore } from './treeStore';
import { useGetRightClickMenu } from './hooks/useGetRightClickMenu';
import MenuLabel from '@/components/MenuLabel';
import LoadingContent from '@/components/Loading/LoadingContent';
import { cloneDeep } from 'lodash';
import aiDatasetService, { IAiDataset, IUpdateAiDatasetRequest } from '@/service/aiDataset';
import AiDatasetManager from '@/components/AiDatasetManager';
import connectionService from '@/service/connection';
import sqlService from '@/service/sql';
// import { flushSync } from 'react-dom';

interface IProps {
  className?: string;
  treeData: ITreeNode[] | null;
  searchValue: string;
  // 数据集管理相关props
  dataSourceId?: number;
}

interface TreeNodeIProps {
  data: ITreeNode;
  level: number;
}

interface IContext {
  treeData: ITreeNode[];
  setTreeData: (value: ITreeNode[] | null) => void;
  searchTreeData: ITreeNode[] | null;
  setSearchTreeData: (value: ITreeNode[] | null) => void;
}

export const Context = createContext<IContext>({} as any);

// 树转平级
const smoothTree = (treeData: ITreeNode[], result: ITreeNode[] = [], parentNode?: ITreeNode) => {
  treeData.forEach((item) => {
    if (parentNode) {
      item.parentNode = parentNode;
      item.level = (parentNode.level || 0) + 1;
    }
    result.push(item);
    if (item.children) {
      smoothTree(item.children, result, item);
    }
  });
  return result;
};

// 平级转树
function tranListToTreeData(list:ITreeNode[], rootValue) {
  const arr:ITreeNode[] = []
  list.forEach((item:ITreeNode) => {
    if (item.parentNode?.uuid === rootValue) {
      arr.push(item)
      const children = tranListToTreeData(list, item.uuid)
      if (children.length) {
        item.children = children
      }
    }
  })
  return arr
}

// 判断是否匹配
const isMatch = (target: string, searchValue: string) => {
  const reg = new RegExp(searchValue, 'i');
  return reg.test(target || '');
};

// 树结构搜索
function searchTree(treeData: ITreeNode[], searchValue: string): ITreeNode[] {
  let result: ITreeNode[] = [];

  // 深度优先遍历
  function dfs(node: ITreeNode, path: ITreeNode[] = []) {
    if (isMatch(node.name, searchValue)) {
      result = [...result, ...path, node];
      return;
    }
    if (!node.children) return;
    node.children.forEach((child) => {
      dfs(child, [...path, node]);
    });
  }

  // 遍历树
  treeData.forEach((node) => dfs(node));

  // 根据uuid去重
  const deWeightList: ITreeNode[] = [];
  result.forEach((item) => {
    // 如果不匹配，说明该节点为path，不需要保留该节点的子元素，就把children置空
    if (!isMatch(item.name, searchValue)) {
      item.children = null;
    }
    deWeightList.findIndex((i) => i.uuid === item.uuid) === -1 && deWeightList.push(item);
  });

  return tranListToTreeData(deWeightList, undefined);
}

const itemHeight = 26; // 每个 item 的高度
const paddingCount = 2;

const Tree = (props: IProps) => {
  const { className, treeData: outerTreeData, searchValue, dataSourceId } = props;
  const [treeData, setTreeData] = useState<ITreeNode[] | null>(null);
  const [smoothTreeData, setSmoothTreeData] = useState<ITreeNode[]>([]);
  const [searchTreeData, setSearchTreeData] = useState<ITreeNode[] | null>(null); // 搜索结果
  const [searchSmoothTreeData, setSearchSmoothTreeData] = useState<ITreeNode[] | null>(null); // 搜索结果 平级

  const [scrollTop, setScrollTop] = useState(0); // 滚动位置 // 继续需要渲染的 item 索引有哪些

  // 数据集管理相关状态
  const [datasets, setDatasets] = useState<IAiDataset[]>([]);
  const [showDatasetManager, setShowDatasetManager] = useState(false);

  const startIdx = useMemo(() => {
    let _startIdx = Math.floor(scrollTop / itemHeight);
    _startIdx = Math.max(_startIdx - paddingCount, 0); // 处理越界情况
    return _startIdx;
  }, [scrollTop]);

  const top = itemHeight * startIdx; // 第一个渲染的 item 到顶部距离

  // 清空treeStore
  useEffect(() => {
    return () => {
      clearTreeStore();
    }
  }, [searchValue]);

  useEffect(() => {
    setTreeData(outerTreeData);
    setScrollTop(0);
  }, [outerTreeData]);

  useEffect(() => {
    if (treeData) {
      const result: ITreeNode[] = [];
      // 添加AI数据集节点到树数据中
      const treeWithDatasets = [...treeData];
      
      // 如果有数据源ID，添加AI数据集节点
      if (dataSourceId) {
        const datasetChildren = datasets.length > 0 ? datasets.map(dataset => ({
          uuid: `dataset-${dataset.id}`,
          key: `dataset-${dataset.id}`,
          name: dataset.name,
          treeNodeType: 'AI_DATASET' as any,
          isLeaf: true,
          children: null,
          extraParams: {
            datasetId: dataset.id,
            dataset: dataset,
          } as any
        })) : null;

        const datasetNode: ITreeNode = {
          uuid: `ai-datasets-${dataSourceId}`,
          key: `ai-datasets-${dataSourceId}`,
          name: `AI数据集 (${datasets.length})`,
          treeNodeType: 'AI_DATASETS' as any,
          isLeaf: datasets.length === 0,
          children: datasetChildren,
          extraParams: {
            dataSourceId,
            datasets,
          } as any
        };
        treeWithDatasets.push(datasetNode);
      }
      
      smoothTree(treeWithDatasets, result);
      setSmoothTreeData(result);
    } else {
      setSmoothTreeData([]);
    }
  }, [treeData, datasets, dataSourceId]);

  // 搜索结果转平级
  useEffect(() => {
    if (searchTreeData) {
      const result: ITreeNode[] = [];
      smoothTree(searchTreeData, result);
      setSearchSmoothTreeData(result);
    } else {
      setSearchSmoothTreeData(null);
    }
  }, [searchTreeData]);

  const treeNodes = useMemo(() => {
    const realNodeList = (searchSmoothTreeData || smoothTreeData).slice(startIdx, startIdx + 50);
    return realNodeList.map((item) => {
      return <TreeNode key={item.uuid} level={item.level || 0} data={item} />;
    });
  }, [smoothTreeData, searchSmoothTreeData, startIdx]);

  useEffect(() => {
    if (searchValue && treeData) {
      const _searchTreeData = searchTree(cloneDeep(treeData), searchValue);
      setSearchTreeData(_searchTreeData);
      setScrollTop(0);
    } else {
      setSearchTreeData(null);
    }
  }, [searchValue]);

  // 加载数据集列表
  const loadDatasets = async () => {
    if (!dataSourceId) return;
    
    try {
      const result = await aiDatasetService.queryAiDatasetList({
        dataSourceId,
        // 不传递databaseName和schemaName，因为AI数据集是跟整个数据源相关的
      });
      if (Array.isArray(result)) {
        setDatasets(result);
      } else {
        setDatasets([]);
      }
    } catch (error) {
      console.error('Failed to load datasets:', error);
      setDatasets([]);
    }
  };

  useEffect(() => {
    loadDatasets();
  }, [dataSourceId]); // 只依赖dataSourceId，不依赖具体的数据库和schema

  // 添加事件监听器处理AI数据集操作
  useEffect(() => {
    const handleShowDatasetManager = () => {
      setShowDatasetManager(true);
    };

    const handleEditDataset = async (event: any) => {
      const dataset = event.detail;
      try {
        const detail = await aiDatasetService.getAiDataset({ id: dataset.id });
        setEditingDataset(detail);
        
        // 加载表选项
        await loadTableOptionsForEdit();
        
        // 设置表单值
        editForm.setFieldsValue({
          name: detail.name,
          description: detail.description,
          tableNames: detail.tableNames || [],
        });
        
        setShowEditModal(true);
      } catch (error) {
        message.error('获取数据集详情失败');
      }
    };

    const handleDeleteDataset = async (event: any) => {
      const dataset = event.detail;
      try {
        await aiDatasetService.deleteAiDataset({ id: dataset.id });
        message.success('数据集删除成功');
        loadDatasets();
      } catch (error) {
        message.error('数据集删除失败');
      }
    };

    window.addEventListener('showDatasetManager', handleShowDatasetManager);
    window.addEventListener('editDataset', handleEditDataset);
    window.addEventListener('deleteDataset', handleDeleteDataset);

    return () => {
      window.removeEventListener('showDatasetManager', handleShowDatasetManager);
      window.removeEventListener('editDataset', handleEditDataset);
      window.removeEventListener('deleteDataset', handleDeleteDataset);
    };
  }, []);

  // 编辑数据集相关状态
  const [editingDataset, setEditingDataset] = useState<IAiDataset | null>(null);
  const [showEditModal, setShowEditModal] = useState(false);
  const [editForm] = Form.useForm();
  const [tableOptions, setTableOptions] = useState<{ value: string; label: string }[]>([]);

  const handleDatasetCreated = () => {
    loadDatasets();
    setShowDatasetManager(false);
  };

  // 加载编辑时的表选项
  const loadTableOptionsForEdit = async () => {
    if (!dataSourceId) return;
    
    try {
      const databases = await connectionService.getDatabaseList({ dataSourceId });
      let allTables: { value: string; label: string }[] = [];
      
      for (const db of databases) {
        try {
          const tables = await sqlService.getAllTableList({
            dataSourceId,
            databaseName: db.name,
            schemaName: undefined,
          });
          if (tables) {
            const dbTables = tables.map(table => ({
              value: db.name + '.' + table.name,
              label: db.name + '.' + table.name,
            }));
            allTables = [...allTables, ...dbTables];
          }
        } catch (error) {
          console.warn(`Failed to load tables from database ${db.name}:`, error);
        }
      }
      setTableOptions(allTables);
    } catch (error) {
      console.error('Failed to load table options:', error);
    }
  };

  // 处理编辑数据集提交
  const handleEditSubmit = async (values: any) => {
    if (!editingDataset) return;
    
    try {
      const updateRequest: IUpdateAiDatasetRequest = {
        id: editingDataset.id!,
        name: values.name,
        description: values.description,
        tableNames: values.tableNames,
      };
      
      await aiDatasetService.updateAiDataset(updateRequest);
      message.success('数据集更新成功');
      
      setShowEditModal(false);
      setEditingDataset(null);
      editForm.resetFields();
      loadDatasets();
    } catch (error) {
      message.error('数据集更新失败');
    }
  };

  return (
    <LoadingContent isLoading={!treeData} className={classnames(className)}>
      <Context.Provider
        value={{
          treeData: treeData!,
          setTreeData: setTreeData!,
          searchTreeData, 
          setSearchTreeData
        }}
      >
        <div className={styles.treeContainer}>
          <div
            className={classnames(styles.scrollBox)}
            onScroll={(e: any) => {
              setScrollTop(e.target.scrollTop);
            }}
          >
            <div
              className={styles.treeListHolder}
              style={{ '--tree-node-count': (searchSmoothTreeData || smoothTreeData)?.length } as any}
            >
              <div style={{ height: top }} />
              {treeNodes}
            </div>
          </div>
          
        </div>

        <AiDatasetManager
          visible={showDatasetManager}
          onCancel={() => setShowDatasetManager(false)}
          dataSourceId={dataSourceId}
          databaseName={undefined}
          schemaName={undefined}
          onDatasetCreated={handleDatasetCreated}
        />

        {/* 编辑数据集弹窗 */}
        <Modal
          title="编辑数据集"
          open={showEditModal}
          onCancel={() => {
            setShowEditModal(false);
            setEditingDataset(null);
            editForm.resetFields();
          }}
          onOk={() => editForm.submit()}
          okText="保存"
          cancelText="取消"
          destroyOnClose
        >
          <Form
            form={editForm}
            layout="vertical"
            onFinish={handleEditSubmit}
          >
            <Form.Item
              name="name"
              label="数据集名称"
              rules={[{ required: true, message: '请输入数据集名称' }]}
            >
              <Input placeholder="请输入数据集名称" />
            </Form.Item>
            
            <Form.Item
              name="description"
              label="描述"
            >
              <Input.TextArea rows={3} placeholder="请输入数据集描述" />
            </Form.Item>
            
            <Form.Item
              name="tableNames"
              label="选择表"
              rules={[{ required: true, message: '请至少选择一张表' }]}
            >
              <Select
                mode="multiple"
                placeholder="请选择要包含在数据集中的表"
                options={tableOptions}
                showSearch
                filterOption={(input, option) =>
                  (option?.label ?? '').toLowerCase().includes(input.toLowerCase())
                }
              />
            </Form.Item>
          </Form>
        </Modal>
      </Context.Provider>
    </LoadingContent>
  );
};

const TreeNode = memo((props: TreeNodeIProps) => {
  const { data: treeNodeData, level } = props;
  const [isLoading, setIsLoading] = useState(false);
  const indentArr = new Array(level).fill('indent');
  const { treeData, setTreeData, searchTreeData, setSearchTreeData } = useContext(Context);

  // 加载数据
  function loadData(_props?: { refresh: boolean; pageNo: number; treeNodeData?: ITreeNode }) {
    const _treeNodeData = _props?.treeNodeData || props.data;
    
    // AI数据集节点不需要特殊处理，使用标准的树展开逻辑
    
    const treeNodeConfig: ITreeConfigItem = treeConfig[_treeNodeData.pretendNodeType || _treeNodeData.treeNodeType];
    setIsLoading(true);
    if (_props?.pageNo === 1 || !_props?.pageNo) {
      insertData(treeData!, _treeNodeData.uuid!, null,[treeData, setTreeData]);
      if(searchTreeData){
        insertData(searchTreeData!, _treeNodeData.uuid!, null,[searchTreeData, setSearchTreeData]);
      }
    }

    treeNodeConfig
      .getChildren?.({
        ..._treeNodeData.extraParams,
        extraParams: {
          ..._treeNodeData.extraParams,
        },
        refresh: _props?.refresh || false,
        pageNo: _props?.pageNo || 1,
      })
      .then((res: any) => {
        if (res.length || res.data) {
          if (res.data) {
            insertData(treeData!, _treeNodeData.uuid!, res.data, [treeData, setTreeData]);
            if(searchTreeData){
              insertData(searchTreeData!, _treeNodeData.uuid!, res.data,[searchTreeData, setSearchTreeData]);
            }
            if (res.hasNextPage) {
              loadData({
                refresh: _props?.refresh || false,
                pageNo: res.pageNo + 1,
              });
            }
          } else {
            insertData(treeData!, _treeNodeData.uuid!, res,[treeData, setTreeData]);
            if(searchTreeData){
              insertData(searchTreeData!, _treeNodeData.uuid!, res,[searchTreeData, setSearchTreeData]);
            }
          }
          setIsLoading(false);
        } else {
          // 处理树可能出现不连续的情况
          if (treeNodeConfig.next) {
            _treeNodeData.pretendNodeType = treeNodeConfig.next;
            loadData();
          } else {
            insertData(treeData!, _treeNodeData.uuid!, [],[treeData, setTreeData]);
            if(searchTreeData){
              insertData(searchTreeData!, _treeNodeData.uuid!, [],[searchTreeData, setSearchTreeData]);
            }
            setIsLoading(false);
          }
        }
      })
      .catch(() => {
        setIsLoading(false);
      });
  }

  // 当前节点是否是focus
  const isFocus = useTreeStore((state) => state.focusId) === treeNodeData.uuid;

  //  在treeData中找到对应的节点，插入数据
  const insertData = (_treeData: ITreeNode[], uuid: string, data: any, originalDataList:any): ITreeNode | null => {
    const [originalData,setOriginalData] = originalDataList
    let result: ITreeNode | null = null;
    for (let i = 0; i < _treeData?.length; i++) {
      if (_treeData[i].uuid === uuid) {
        result = _treeData[i];
        if (data) {
          data.map((item: any) => {
            item.parentNode = result;
          });
          // 对于展开操作，直接设置children而不是追加
          result.children = data;
        } else {
          result.children = null;
        }
        setOriginalData?.(cloneDeep([...(originalData || [])]));
        break;
      } else {
        if (_treeData[i].children) {
          result = insertData(_treeData[i].children!, uuid, data, originalDataList);
          if (result) {
            break;
          }
        }
      }
    }
    return result;
  };

  //展开-收起
  const handleClick = () => {
    if (treeNodeData?.children) {
      insertData(treeData!, treeNodeData.uuid!, null,[treeData, setTreeData]);
      if(searchTreeData){
        insertData(searchTreeData!, treeNodeData.uuid!, null,[searchTreeData, setSearchTreeData]);
      }
    } else {
      loadData({ refresh: false, pageNo: 1, treeNodeData });
    }
  };

  // 找到对应的icon
  const recognizeIcon = (treeNodeType: TreeNodeType) => {
    if (treeNodeType === TreeNodeType.DATA_SOURCE) {
      return databaseMap[treeNodeData.extraParams!.databaseType!]?.icon;
    } else if ((treeNodeType as string) === 'AI_DATASETS') {
      return 'STAR_SVG'; // 外层AI数据集根节点使用star图标
    } else if ((treeNodeType as string) === 'AI_DATASET') {
      return '\ue63e'; // 内层具体数据集使用表图标
    } else {
      return (
        switchIcon[treeNodeType]?.[treeNodeData.children ? 'unfoldIcon' : 'icon'] || switchIcon[treeNodeType]?.icon
      );
    }
  };

  // 点击节点
  const handelClickTreeNode = () => {
    useCommonStore.setState({
      focusedContent: (treeNodeData.name || '') as any,
    });
    if(treeNodeData.treeNodeType === TreeNodeType.TABLE){
      setCurrentWorkspaceGlobalExtend({
        code: 'viewDDL',
        uniqueData: {
          dataSourceId: treeNodeData.extraParams?.dataSourceId,
          dataSourceName: treeNodeData.extraParams?.dataSourceName,
          databaseName: treeNodeData.extraParams?.databaseName,
          databaseType: treeNodeData.extraParams?.databaseType,
          schemaName: treeNodeData.extraParams?.schemaName,
          tableName: treeNodeData.name,
        }
      });
    }
    setFocusId(treeNodeData.uuid || '');

    setFocusTreeNode({
      dataSourceId: treeNodeData.extraParams!.dataSourceId,
      dataSourceName: treeNodeData.extraParams!.dataSourceName,
      databaseType: treeNodeData.extraParams!.databaseType,
      databaseName: treeNodeData.extraParams?.databaseName,
      schemaName: treeNodeData.extraParams?.schemaName,
    });
  };

  // 双击节点
  const handelDoubleClickTreeNode = () => {
    if (
      treeNodeData.treeNodeType === TreeNodeType.TABLE ||
      treeNodeData.treeNodeType === TreeNodeType.VIEW ||
      treeNodeData.treeNodeType === TreeNodeType.PROCEDURE ||
      treeNodeData.treeNodeType === TreeNodeType.FUNCTION ||
      treeNodeData.treeNodeType === TreeNodeType.SEQUENCE ||
      treeNodeData.treeNodeType === TreeNodeType.TRIGGER
    ) {
      rightClickMenu.find((item) => (item as any).doubleClickTrigger)?.onClick(treeNodeData);
    } else {
      handleClick();
    }
  };

  // 处理AI数据集节点的右键菜单
  const getAIDatasetRightClickMenu = () => {
    if (treeNodeData.treeNodeType === 'AI_DATASETS' as any) {
      // AI数据集根节点右键菜单
      return [
        {
          key: 'manage',
          labelProps: {
            icon: '\ue630',
            label: '管理数据集',
          },
          onClick: () => {
            // 触发显示数据集管理弹窗
            const event = new CustomEvent('showDatasetManager');
            window.dispatchEvent(event);
          },
        },
      ];
    } else if (treeNodeData.treeNodeType === 'AI_DATASET' as any) {
      // 单个数据集节点右键菜单
      const dataset = (treeNodeData.extraParams as any)?.dataset;
      return [
        {
          key: 'edit',
          labelProps: {
            icon: '\ue602', // 编辑图标，参考数据表右键菜单
            label: '编辑',
          },
          onClick: () => {
            // 触发编辑数据集
            const event = new CustomEvent('editDataset', { detail: dataset });
            window.dispatchEvent(event);
          },
        },
        {
          key: 'delete',
          labelProps: {
            icon: '\ue6a7', // 删除图标，参考数据表右键菜单
            label: '删除',
          },
          onClick: () => {
            // 触发删除数据集
            const event = new CustomEvent('deleteDataset', { detail: dataset });
            window.dispatchEvent(event);
          },
        },
      ];
    }
    return [];
  };

  const rightClickMenu = (treeNodeData.treeNodeType as string) === 'AI_DATASETS' || (treeNodeData.treeNodeType as string) === 'AI_DATASET' 
    ? getAIDatasetRightClickMenu()
    : useGetRightClickMenu({
        treeNodeData,
        loadData,
      });

  const treeNodeDom = useMemo(() => {
    const dropdownsItems: any = rightClickMenu.map((item) => {
      return {
        key: item.key,
        onClick: () => {
          item.onClick(treeNodeData);
        },
        label: <MenuLabel icon={item.labelProps.icon} label={item.labelProps.label} />,
      };
    });
    return (
      <Dropdown
        trigger={['contextMenu']}
        menu={{
          items: dropdownsItems,
          style: dropdownsItems?.length ? {} : { display: 'none' }, // 有菜单项才显示
        }}
        overlayStyle={{
          zIndex: 1080,
        }}
      >
        <Tooltip placement="right" color={window._AppThemePack?.colorPrimary} title={treeNodeData.comment}>
          <div
            className={classnames(styles.treeNode, { [styles.treeNodeFocus]: isFocus })}
            onClick={handelClickTreeNode}
            onContextMenu={handelClickTreeNode}
            onDoubleClick={handelDoubleClickTreeNode}
            data-chat2db-general-can-copy-element
          >
            <div className={styles.left}>
              {indentArr.map((item, i) => {
                return <div key={i} className={styles.indent} />;
              })}
            </div>
            <div className={styles.right}>
              {!treeNodeData.isLeaf && (
                <div onClick={handleClick} className={classnames(styles.arrows, { [styles.loadingArrows]: isLoading })}>
                  {isLoading ? (
                    <LoadingGracile />
                  ) : (
                    <Iconfont
                      className={classnames(styles.arrowsIcon, {
                        [styles.rotateArrowsIcon]: treeNodeData.children,
                      })}
                      code="&#xe641;"
                    />
                  )}
                </div>
              )}
              <div className={styles.dblclickArea}>
                <div className={styles.typeIcon}>
                  {recognizeIcon(treeNodeData.treeNodeType) === 'STAR_SVG' ? (
                    <img src={StarIcon} alt="AI Dataset" style={{ width: 14, height: 14 }} />
                  ) : (
                    <Iconfont code={recognizeIcon(treeNodeData.treeNodeType)!} />
                  )}
                </div>
                <div className={styles.contentText}>
                  <div className={styles.name} dangerouslySetInnerHTML={{ __html: treeNodeData.name }} />
                  {treeNodeData.treeNodeType === TreeNodeType.COLUMN && (
                    <div className={styles.type}>
                      {/* 转小写 */}
                      {treeNodeData.columnType?.toLowerCase()}
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </Tooltip>
      </Dropdown>
    );
  }, [isFocus, isLoading, rightClickMenu, treeNodeData.children]);

  return treeNodeDom;
});


export default memo(Tree);
